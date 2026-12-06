package chronos.tech.application.port.out;

import java.time.LocalDateTime;
import java.util.List;

public interface GoogleFormsPort {
    FormularioCriado criarFormularioInscricao(String tituloEvento, String descricaoEvento);
    List<RespostaFormulario> buscarRespostas(String formId);

    record FormularioCriado(String formId, String urlResposta) {}
    record RespostaFormulario(String responseId, LocalDateTime enviadaEm,
                              String nome, String email, String telefone, boolean aceitaEmail) {}
}