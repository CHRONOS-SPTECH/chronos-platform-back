package chronos.tech.infrastructure.adapter.out.google;

import chronos.tech.application.port.out.GoogleFormsPort;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.UserCredentials;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Component
@ConditionalOnProperty(name = "chronos.google.enabled", havingValue = "true", matchIfMissing = false)
@Slf4j
public class GoogleFormsRestAdapter implements GoogleFormsPort {

    // Estes títulos são a "chave" para achar as respostas depois. Não renomeie sem pensar.
    private static final String Q_NOME = "Nome completo";
    private static final String Q_EMAIL = "E-mail"; // compatibilidade com formulários antigos
    private static final String Q_TELEFONE = "Telefone com DDD";
    private static final String Q_ACEITE = "Quero receber por e-mail os próximos eventos";

    private static final ParameterizedTypeReference<Map<String, Object>> JSON = new ParameterizedTypeReference<>() {};

    private final GoogleCredentials credentials;
    private final String authMode;
    private final String oauthClientId;
    private final String oauthClientSecret;
    private final String oauthRefreshToken;
    private volatile GoogleCredentials oauthCredentials;
    private final RestClient forms;
    private final RestClient drive;

    @Autowired
    public GoogleFormsRestAdapter(
            @Value("${chronos.google.auth-mode:service-account}") String authMode,
            @Value("${chronos.google.credentials-path:/run/secrets/google-forms.json}") String caminhoChave,
            @Value("${chronos.google.oauth.client-id:}") String oauthClientId,
            @Value("${chronos.google.oauth.client-secret:}") String oauthClientSecret,
            @Value("${chronos.google.oauth.refresh-token:}") String oauthRefreshToken
    ) {
        this.authMode = authMode;
        this.oauthClientId = oauthClientId;
        this.oauthClientSecret = oauthClientSecret;
        this.oauthRefreshToken = oauthRefreshToken;

        GoogleCredentials loadedCredentials;
        if ("service-account".equalsIgnoreCase(authMode)) {
            if (caminhoChave == null || caminhoChave.isBlank()) {
                log.warn("Google Forms habilitado, mas o caminho de credenciais não foi configurado. Integração ficará indisponível.");
                loadedCredentials = null;
            } else {
                File chaveArquivo = new File(caminhoChave);
                if (!chaveArquivo.exists() || !chaveArquivo.isFile() || !chaveArquivo.canRead()) {
                    log.warn("Google Forms habilitado, mas credenciais não encontradas em {}. Integração ficará indisponível.", caminhoChave);
                    loadedCredentials = null;
                } else {
                    try (var chave = new FileInputStream(chaveArquivo)) {
                        loadedCredentials = GoogleCredentials.fromStream(chave).createScoped(scopes());
                    } catch (IOException e) {
                        log.warn("Não foi possível carregar as credenciais do Google em {}. Integração ficará indisponível.", caminhoChave, e);
                        loadedCredentials = null;
                    }
                }
            }

        } else if ("oauth-user".equalsIgnoreCase(authMode)) {
            // Credenciais OAuth são criadas sob demanda; esta inicialização não exige refresh token.
            loadedCredentials = null;
        } else {
            throw new IllegalArgumentException("GOOGLE_AUTH_MODE deve ser service-account ou oauth-user");
        }
        this.credentials = loadedCredentials;

        this.forms = criarClienteGoogle("https://forms.googleapis.com/v1");
        this.drive = criarClienteGoogle("https://www.googleapis.com/drive/v3");
    }

    GoogleFormsRestAdapter(RestClient forms, RestClient drive) {
        this.authMode = "test";
        this.oauthClientId = "";
        this.oauthClientSecret = "";
        this.oauthRefreshToken = "";
        this.credentials = null;
        this.forms = forms;
        this.drive = drive;
    }

    @Override
    public FormularioCriado criarFormularioInscricao(String tituloEvento, String descricaoEvento) {
        // 1) cria o formulário vazio. title aparece para quem responde; documentTitle nomeia o arquivo no Drive.
        String tituloFormulario = "Inscrição: " + tituloEvento;
        Map<String, Object> form = forms.post().uri("/forms")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("info", Map.of(
                        "title", tituloFormulario,
                        "documentTitle", tituloFormulario)))
                .retrieve().body(JSON);
        String formId = (String) form.get("formId");
        String urlResposta = (String) form.get("responderUri");

        // 2) descrição e perguntas
        String descricao = descricaoEvento == null || descricaoEvento.isBlank()
                ? "Preencha para se inscrever." : descricaoEvento;
        enviar(forms, "/forms/{id}:batchUpdate", formId, Map.of("requests", List.of(
                Map.of("updateSettings", Map.of(
                        "settings", Map.of("emailCollectionType", "RESPONDER_INPUT"),
                        "updateMask", "emailCollectionType")),
                descricaoDoFormulario(descricao),
                textoCurto(0, Q_NOME), textoCurto(1, Q_TELEFONE,
                        "Informe DDD + número (10 ou 11 dígitos), por exemplo: 11987654321."),
                caixaDeMarcar(2, Q_ACEITE, "Sim"))));

        // 3) publica: formulários criados pela API nascem "despublicados"
        enviar(forms, "/forms/{id}:setPublishSettings", formId, Map.of(
                "publishSettings", Map.of("publishState",
                        Map.of("isPublished", true, "isAcceptingResponses", true)),
                "updateMask", "publishState"));

        // 4) qualquer pessoa com o link pode responder (permissão do Drive)
        enviar(drive, "/files/{id}/permissions", formId,
                Map.of("type", "anyone", "role", "reader", "view", "published"));

        return new FormularioCriado(formId, urlResposta);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<RespostaFormulario> buscarRespostas(String formId) {
        // As respostas vêm indexadas por "questionId", então primeiro descobrimos o id de cada pergunta.
        Map<String, Object> form = forms.get().uri("/forms/{id}", formId)
                .retrieve().body(JSON);
        Map<String, String> idPorTitulo = new HashMap<>();
        for (var item : (List<Map<String, Object>>) form.getOrDefault("items", List.of())) {
            var questionItem = (Map<String, Object>) item.get("questionItem");
            if (questionItem != null) {
                var pergunta = (Map<String, Object>) questionItem.get("question");
                idPorTitulo.put((String) item.get("title"), (String) pergunta.get("questionId"));
            }
        }

        List<RespostaFormulario> resultado = new ArrayList<>();
        String pagina = null;
        do {
            String token = pagina;
            Map<String, Object> corpo = forms.get()
                    .uri(u -> u.path("/forms/{id}/responses")
                            .queryParamIfPresent("pageToken", Optional.ofNullable(token)).build(formId))
                    .retrieve().body(JSON);

            for (var r : (List<Map<String, Object>>) corpo.getOrDefault("responses", List.of())) {
                var respostas = (Map<String, Object>) r.getOrDefault("answers", Map.of());
                resultado.add(new RespostaFormulario(
                        (String) r.get("responseId"),
                        LocalDateTime.ofInstant(Instant.parse((String) r.get("lastSubmittedTime")),
                                ZoneId.of("America/Sao_Paulo")),
                        valor(respostas, idPorTitulo.get(Q_NOME)),
                        emailRespondente(r, respostas, idPorTitulo.get(Q_EMAIL)),
                        valor(respostas, idPorTitulo.get(Q_TELEFONE)),
                        !valor(respostas, idPorTitulo.get(Q_ACEITE)).isEmpty()));
            }
            pagina = (String) corpo.get("nextPageToken");
        } while (pagina != null);
        return resultado;
    }

    // ---------- auxiliares ----------

    private String bearer() {   // o "crachá" temporário que o Google dá ao robô
        try {
            GoogleCredentials activeCredentials = "oauth-user".equalsIgnoreCase(authMode)
                    ? oauthCredentials() : credentials;
            if (activeCredentials == null) {
                throw new IllegalStateException("Credenciais do Google não configuradas ou arquivo indisponível");
            }
            activeCredentials.refreshIfExpired();
            return "Bearer " + activeCredentials.getAccessToken().getTokenValue();
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível obter o token do Google", e);
        }
    }

    private RestClient criarClienteGoogle(String baseUrl) {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().set("Authorization", bearer());
                    return execution.execute(request, body);
                })
                .build();
    }

    private GoogleCredentials oauthCredentials() {
        GoogleCredentials current = oauthCredentials;
        if (current != null) return current;
        synchronized (this) {
            if (oauthCredentials == null) {
                if (oauthClientId.isBlank() || oauthClientSecret.isBlank() || oauthRefreshToken.isBlank()) {
                    throw new IllegalStateException("OAuth do Google incompleto: configure GOOGLE_OAUTH_CLIENT_ID, "
                            + "GOOGLE_OAUTH_CLIENT_SECRET e GOOGLE_OAUTH_REFRESH_TOKEN");
                }
                oauthCredentials = UserCredentials.newBuilder()
                        .setClientId(oauthClientId)
                        .setClientSecret(oauthClientSecret)
                        .setRefreshToken(oauthRefreshToken)
                        .setTokenServerUri(URI.create("https://oauth2.googleapis.com/token"))
                        .build();
            }
            return oauthCredentials;
        }
    }

    private static List<String> scopes() {
        return List.of(
                "https://www.googleapis.com/auth/forms.body",
                "https://www.googleapis.com/auth/forms.responses.readonly",
                "https://www.googleapis.com/auth/drive.file");
    }

    private void enviar(RestClient cliente, String caminho, String id, Object corpo) {
        cliente.post().uri(caminho, id)
                .contentType(MediaType.APPLICATION_JSON)
                .body(corpo).retrieve().toBodilessEntity();
    }

    @SuppressWarnings("unchecked")
    private static String valor(Map<String, Object> respostas, String questionId) {
        if (questionId == null || respostas.get(questionId) == null) return "";
        var resposta = (Map<String, Object>) respostas.get(questionId);
        var textAnswers = (Map<String, Object>) resposta.get("textAnswers");
        var lista = (List<Map<String, Object>>) textAnswers.get("answers");
        return lista == null || lista.isEmpty() ? "" : String.valueOf(lista.get(0).get("value")).trim();
    }

    @SuppressWarnings("unchecked")
    private static String emailRespondente(Map<String, Object> resposta, Map<String, Object> respostas,
                                           String questionIdEmailAntiga) {
        String emailColetado = Objects.toString(resposta.get("respondentEmail"), "").trim();
        return emailColetado.isEmpty() ? valor(respostas, questionIdEmailAntiga) : emailColetado;
    }

    private static Map<String, Object> descricaoDoFormulario(String descricao) {
        return Map.of("updateFormInfo", Map.of(
                "info", Map.of("description", descricao), "updateMask", "description"));
    }

    private static Map<String, Object> textoCurto(int posicao, String titulo) {
        return textoCurto(posicao, titulo, null);
    }

    private static Map<String, Object> textoCurto(int posicao, String titulo, String descricao) {
        Map<String, Object> item = new HashMap<>();
        item.put("title", titulo);
        if (descricao != null && !descricao.isBlank()) item.put("description", descricao);
        item.put("questionItem", Map.of("question", Map.of(
                "required", true, "textQuestion", Map.of("paragraph", false))));
        return Map.of("createItem", Map.of("item", item, "location", Map.of("index", posicao)));
    }

    private static Map<String, Object> caixaDeMarcar(int posicao, String titulo, String opcao) {
        return item(posicao, titulo, Map.of("required", false, "choiceQuestion",
                Map.of("type", "CHECKBOX", "options", List.of(Map.of("value", opcao)))));
    }

    private static Map<String, Object> item(int posicao, String titulo, Map<String, Object> pergunta) {
        return Map.of("createItem", Map.of(
                "item", Map.of("title", titulo, "questionItem", Map.of("question", pergunta)),
                "location", Map.of("index", posicao)));
    }
}
