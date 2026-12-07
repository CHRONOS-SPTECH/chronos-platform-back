package chronos.tech.infrastructure.adapter.in.google;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GoogleOAuthSetupControllerTest {
    @Test
    void authorizeRedirecionaComStateNaoReutilizavelECacheDesabilitado() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        var controller = new GoogleOAuthSetupController("client", "secret", "http://localhost/callback", mock(RestClient.class));

        var response = controller.authorize(request);

        assertEquals(302, response.getStatusCode().value());
        assertNotNull(response.getHeaders().getCacheControl());
        String location = response.getHeaders().getLocation().toString();
        String state = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("state");
        assertNotNull(state);
        assertEquals("offline", UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("access_type"));
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> controller.callback("", state, null, request)).getStatusCode().value());
    }

    @Test
    void bloqueiaOrigemRemotaConfiguracaoAusenteECallbackInvalido() {
        HttpServletRequest remote = mock(HttpServletRequest.class);
        when(remote.getRemoteAddr()).thenReturn("192.0.2.1");
        var configured = new GoogleOAuthSetupController("client", "secret", "http://localhost/callback", mock(RestClient.class));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> configured.authorize(remote))
                .getStatusCode().value());

        HttpServletRequest local = mock(HttpServletRequest.class);
        when(local.getRemoteAddr()).thenReturn("::1");
        var missingConfig = new GoogleOAuthSetupController("", "", "http://localhost/callback", mock(RestClient.class));
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> missingConfig.authorize(local))
                .getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> configured.callback(null, null, "access_denied", local)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> configured.callback("code", "invalid", null, local)).getStatusCode().value());
    }

    @Test
    void callbackTrocaCodigoPorRefreshTokenEAplicaHeadersPrivados() {
        var builder = RestClient.builder().baseUrl("https://oauth2.googleapis.com/token");
        var server = MockRestServiceServer.bindTo(builder).build();
        var controller = new GoogleOAuthSetupController("client-id", "client-secret",
                "http://localhost:8080/oauth2/google/callback", builder.build());
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        String location = controller.authorize(request).getHeaders().getLocation().toString();
        String state = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("state");
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("client_id=client-id"),
                        org.hamcrest.Matchers.containsString("code=auth-code"),
                        org.hamcrest.Matchers.containsString("grant_type=authorization_code"))))
                .andRespond(withSuccess("{\"refresh_token\":\"refresh-secret\"}", MediaType.APPLICATION_JSON));

        var response = controller.callback("auth-code", state, null, request);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("refresh-secret", response.getBody().get("refresh_token"));
        assertEquals("no-cache", response.getHeaders().getFirst("Pragma"));
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertEquals("no-referrer", response.getHeaders().getFirst("Referrer-Policy"));
        server.verify();
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> controller.callback("auth-code", state, null, request)).getStatusCode().value());
    }

    @Test
    void rejeitaRetornoDoGoogleSemRefreshToken() {
        var builder = RestClient.builder().baseUrl("https://oauth2.googleapis.com/token");
        var server = MockRestServiceServer.bindTo(builder).build();
        var controller = new GoogleOAuthSetupController("client-id", "client-secret", "http://localhost/callback", builder.build());
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("::1");
        String location = controller.authorize(request).getHeaders().getLocation().toString();
        String state = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("state");
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withSuccess("{\"access_token\":\"access-only\"}", MediaType.APPLICATION_JSON));

        var failure = assertThrows(ResponseStatusException.class,
                () -> controller.callback("auth-code", state, null, request));

        assertEquals(400, failure.getStatusCode().value());
        assertTrue(failure.getReason().contains("no refresh token"));
        server.verify();
    }
}
