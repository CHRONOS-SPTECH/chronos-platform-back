package chronos.tech.infrastructure.adapter.out.google;

import chronos.tech.application.port.out.GoogleFormsPort;
import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.FileInputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Component
@ConditionalOnProperty(name = "chronos.google.enabled", havingValue = "true")
public class GoogleFormsRestAdapter implements GoogleFormsPort {

    // Estes títulos são a "chave" para achar as respostas depois. Não renomeie sem pensar.
    private static final String Q_NOME = "Nome completo";
    private static final String Q_EMAIL = "E-mail";
    private static final String Q_TELEFONE = "Telefone com DDD";
    private static final String Q_ACEITE = "Quero receber por e-mail os próximos eventos";

    private static final ParameterizedTypeReference<Map<String, Object>> JSON = new ParameterizedTypeReference<>() {};

    private final GoogleCredentials credentials;
    private final RestClient forms = RestClient.create("https://forms.googleapis.com/v1");
    private final RestClient drive = RestClient.create("https://www.googleapis.com/drive/v3");

    public GoogleFormsRestAdapter(@Value("${chronos.google.credentials-path}") String caminhoChave) throws IOException {
        try (var chave = new FileInputStream(caminhoChave)) {
            this.credentials = GoogleCredentials.fromStream(chave).createScoped(List.of(
                    "https://www.googleapis.com/auth/forms.body",
                    "https://www.googleapis.com/auth/forms.responses.readonly",
                    "https://www.googleapis.com/auth/drive.file"));
        }
    }

    @Override
    public FormularioCriado criarFormularioInscricao(String tituloEvento, String descricaoEvento) {
        // 1) cria o formulário vazio: nesta chamada a API só aceita o título
        Map<String, Object> form = forms.post().uri("/forms")
                .header("Authorization", bearer()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("info", Map.of("title", "Inscrição: " + tituloEvento)))
                .retrieve().body(JSON);
        String formId = (String) form.get("formId");
        String urlResposta = (String) form.get("responderUri");

        // 2) descrição e perguntas
        String descricao = descricaoEvento == null || descricaoEvento.isBlank()
                ? "Preencha para se inscrever." : descricaoEvento;
        enviar(forms, "/forms/{id}:batchUpdate", formId, Map.of("requests", List.of(
                descricaoDoFormulario(descricao),
                textoCurto(0, Q_NOME), textoCurto(1, Q_EMAIL), textoCurto(2, Q_TELEFONE),
                caixaDeMarcar(3, Q_ACEITE, "Sim"))));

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
                .header("Authorization", bearer()).retrieve().body(JSON);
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
                    .header("Authorization", bearer()).retrieve().body(JSON);

            for (var r : (List<Map<String, Object>>) corpo.getOrDefault("responses", List.of())) {
                var respostas = (Map<String, Object>) r.getOrDefault("answers", Map.of());
                resultado.add(new RespostaFormulario(
                        (String) r.get("responseId"),
                        LocalDateTime.ofInstant(Instant.parse((String) r.get("lastSubmittedTime")),
                                ZoneId.of("America/Sao_Paulo")),
                        valor(respostas, idPorTitulo.get(Q_NOME)),
                        valor(respostas, idPorTitulo.get(Q_EMAIL)),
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
            credentials.refreshIfExpired();
            return "Bearer " + credentials.getAccessToken().getTokenValue();
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível obter o token do Google", e);
        }
    }

    private void enviar(RestClient cliente, String caminho, String id, Object corpo) {
        cliente.post().uri(caminho, id)
                .header("Authorization", bearer()).contentType(MediaType.APPLICATION_JSON)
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

    private static Map<String, Object> descricaoDoFormulario(String descricao) {
        return Map.of("updateFormInfo", Map.of(
                "info", Map.of("description", descricao), "updateMask", "description"));
    }

    private static Map<String, Object> textoCurto(int posicao, String titulo) {
        return item(posicao, titulo, Map.of("required", true, "textQuestion", Map.of("paragraph", false)));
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