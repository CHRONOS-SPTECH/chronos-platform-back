package chronos.tech.infrastructure.adapter.in.google;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.InetAddress;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;

/** Local-only, one-time OAuth bootstrap. Disabled by default and guarded to loopback clients. */
@RestController
@ConditionalOnProperty(name = "chronos.google.oauth.setup-enabled", havingValue = "true")
public class GoogleOAuthSetupController {
    private static final String AUTHORIZATION_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private static final List<String> SCOPES = List.of(
            "https://www.googleapis.com/auth/forms.body",
            "https://www.googleapis.com/auth/forms.responses.readonly",
            "https://www.googleapis.com/auth/drive.file");
    private static final ParameterizedTypeReference<Map<String, Object>> JSON = new ParameterizedTypeReference<>() {};
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final RestClient tokenClient;
    private final ConcurrentHashMap<String, Instant> pendingStates = new ConcurrentHashMap<>();

    public GoogleOAuthSetupController(
            @Value("${chronos.google.oauth.client-id:}") String clientId,
            @Value("${chronos.google.oauth.client-secret:}") String clientSecret,
            @Value("${chronos.google.oauth.redirect-uri:http://localhost:8080/oauth2/google/callback}") String redirectUri
    ) {
        this(clientId, clientSecret, redirectUri, RestClient.create(TOKEN_ENDPOINT));
    }

    GoogleOAuthSetupController(String clientId, String clientSecret, String redirectUri, RestClient tokenClient) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.tokenClient = tokenClient;
    }

    @GetMapping("/oauth2/google/authorize")
    public ResponseEntity<Void> authorize(HttpServletRequest request) {
        requireLocalRequest(request);
        requireOAuthClient();
        pendingStates.entrySet().removeIf(entry -> entry.getValue().isBefore(Instant.now()));

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        pendingStates.put(state, Instant.now().plusSeconds(600));

        String url = UriComponentsBuilder.fromUriString(AUTHORIZATION_ENDPOINT)
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", String.join(" ", SCOPES))
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("include_granted_scopes", "true")
                .queryParam("state", state)
                .build().encode().toUriString();

        return ResponseEntity.status(302)
                .header(HttpHeaders.LOCATION, url)
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/oauth2/google/callback")
    public ResponseEntity<Map<String, String>> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletRequest request
    ) {
        requireLocalRequest(request);
        if (error != null) {
            throw new ResponseStatusException(BAD_REQUEST, "Google OAuth authorization was denied: " + error);
        }
        Instant expiresAt = state == null ? null : pendingStates.remove(state);
        if (expiresAt == null || expiresAt.isBefore(Instant.now()) || code == null || code.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "OAuth state is missing, expired, or invalid");
        }
        requireOAuthClient();

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("code", code);
        form.add("redirect_uri", redirectUri);
        form.add("grant_type", "authorization_code");

        Map<String, Object> tokenResponse;
        try {
            tokenResponse = tokenClient.post()
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JSON);
        } catch (Exception exception) {
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR,
                    "Google token exchange failed; verify the OAuth client and exact redirect URI");
        }

        Object refreshTokenValue = tokenResponse == null ? null : tokenResponse.get("refresh_token");
        if (!(refreshTokenValue instanceof String refreshToken) || refreshToken.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "Google returned no refresh token. Revoke this app's prior consent and authorize again.");
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .header("Referrer-Policy", "no-referrer")
                .body(Map.of(
                        "message", "OAuth concluído. Guarde o refresh_token como segredo e feche esta página.",
                        "refresh_token", refreshToken));
    }

    private void requireOAuthClient() {
        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "Configure GOOGLE_OAUTH_CLIENT_ID e GOOGLE_OAUTH_CLIENT_SECRET");
        }
    }

    private static void requireLocalRequest(HttpServletRequest request) {
        try {
            if (!InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress()) {
                throw new ResponseStatusException(FORBIDDEN, "OAuth setup endpoint is local-only");
            }
        } catch (java.net.UnknownHostException exception) {
            throw new ResponseStatusException(FORBIDDEN, "OAuth setup endpoint is local-only");
        }
    }
}
