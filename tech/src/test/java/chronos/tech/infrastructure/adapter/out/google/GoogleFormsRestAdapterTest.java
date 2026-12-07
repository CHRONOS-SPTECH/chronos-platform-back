package chronos.tech.infrastructure.adapter.out.google;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import org.springframework.http.HttpStatus;

class GoogleFormsRestAdapterTest {
    @Test
    void rejeitaModoDeAutenticacaoGoogleNaoSuportadoAntesDeAbrirConexao() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> new GoogleFormsRestAdapter("password", "unused.json", "", "", ""));
        assertTrue(error.getMessage().contains("GOOGLE_AUTH_MODE"));
    }

    @Test
    void criaFormularioConfiguraPerguntasPublicacaoEPermissao() {
        RestClient.Builder formsBuilder = RestClient.builder().baseUrl("https://forms.test/v1");
        RestClient.Builder driveBuilder = RestClient.builder().baseUrl("https://drive.test/v3");
        MockRestServiceServer formsServer = MockRestServiceServer.bindTo(formsBuilder).build();
        MockRestServiceServer driveServer = MockRestServiceServer.bindTo(driveBuilder).build();
        GoogleFormsRestAdapter adapter = new GoogleFormsRestAdapter(formsBuilder.build(), driveBuilder.build());
        formsServer.expect(requestTo("https://forms.test/v1/forms"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andRespond(withSuccess("{\"formId\":\"form-1\",\"responderUri\":\"https://forms.test/respond\"}", MediaType.APPLICATION_JSON));
        formsServer.expect(requestTo("https://forms.test/v1/forms/form-1:batchUpdate"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andRespond(withNoContent());
        formsServer.expect(requestTo("https://forms.test/v1/forms/form-1:setPublishSettings"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andRespond(withNoContent());
        driveServer.expect(requestTo("https://drive.test/v3/files/form-1/permissions"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andRespond(withNoContent());

        var created = adapter.criarFormularioInscricao("Encontro", " ");

        assertEquals("form-1", created.formId());
        assertEquals("https://forms.test/respond", created.urlResposta());
        formsServer.verify();
        driveServer.verify();
    }

    @Test
    void carregaRespostasPaginadasComEmailColetadoOuLegado() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://forms.test/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GoogleFormsRestAdapter adapter = new GoogleFormsRestAdapter(builder.build(), builder.build());
        server.expect(requestTo("https://forms.test/v1/forms/form-1"))
                .andRespond(withSuccess("""
                        {"items":[
                          {"title":"Nome completo","questionItem":{"question":{"questionId":"q1"}}},
                          {"title":"E-mail","questionItem":{"question":{"questionId":"q2"}}},
                          {"title":"Telefone com DDD","questionItem":{"question":{"questionId":"q3"}}},
                          {"title":"Quero receber por e-mail os próximos eventos","questionItem":{"question":{"questionId":"q4"}}},
                          {"title":"Texto sem pergunta"}
                        ]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://forms.test/v1/forms/form-1/responses"))
                .andRespond(withSuccess("""
                        {"responses":[{"responseId":"r1","lastSubmittedTime":"2026-12-07T12:00:00Z",
                          "respondentEmail":"ana@example.com","answers":{
                            "q1":{"textAnswers":{"answers":[{"value":" Ana "}]}},
                            "q3":{"textAnswers":{"answers":[{"value":" 11999999999 "}]}},
                            "q4":{"textAnswers":{"answers":[{"value":"Sim"}]}}
                          }}],"nextPageToken":"next"}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://forms.test/v1/forms/form-1/responses?pageToken=next"))
                .andRespond(withSuccess("""
                        {"responses":[{"responseId":"r2","lastSubmittedTime":"2026-12-08T12:00:00Z",
                          "answers":{"q1":{"textAnswers":{"answers":[{"value":"Bia"}]}},
                            "q2":{"textAnswers":{"answers":[{"value":" bia@example.com "}]}},
                            "q3":{"textAnswers":{"answers":[]}}}}]}
                        """, MediaType.APPLICATION_JSON));

        var result = adapter.buscarRespostas("form-1");

        assertEquals(2, result.size());
        assertEquals("Ana", result.get(0).nome());
        assertEquals("ana@example.com", result.get(0).email());
        assertEquals("11999999999", result.get(0).telefone());
        assertTrue(result.get(0).aceitaEmail());
        assertEquals("bia@example.com", result.get(1).email());
        assertEquals("", result.get(1).telefone());
        assertFalse(result.get(1).aceitaEmail());
        assertEquals(9, result.get(0).enviadaEm().getHour());
        server.verify();
    }

    @Test
    void respostaVaziaOuSemPerguntasConhecidasGeraCamposSegurosEEmailLegado() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://forms.test/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GoogleFormsRestAdapter adapter = new GoogleFormsRestAdapter(builder.build(), builder.build());
        server.expect(requestTo("https://forms.test/v1/forms/form-empty"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://forms.test/v1/forms/form-empty/responses"))
                .andRespond(withSuccess("{\"responses\":[{\"responseId\":\"empty\","
                        + "\"lastSubmittedTime\":\"2026-12-07T12:00:00Z\",\"answers\":{}}]}", MediaType.APPLICATION_JSON));

        var empty = adapter.buscarRespostas("form-empty");
        assertEquals(1, empty.size());
        assertEquals("", empty.getFirst().nome());
        assertEquals("", empty.getFirst().email());
        assertEquals("", empty.getFirst().telefone());
        assertFalse(empty.getFirst().aceitaEmail());
        server.verify();
    }

    @Test
    void iniciaSemFalharQuandoArquivoDeCredenciaisNaoExiste() {
        assertDoesNotThrow(() -> new GoogleFormsRestAdapter(
                "service-account", "arquivo-inexistente.json", "", "", ""));
    }
}
