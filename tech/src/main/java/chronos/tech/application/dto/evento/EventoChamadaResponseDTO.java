package chronos.tech.application.dto.evento;

import java.time.LocalDate;
import java.util.List;

public record EventoChamadaResponseDTO(
        Integer id_evento,
        LocalDate data_evento,
        boolean pode_editar,
        List<ParticipanteChamadaDTO> alunos,
        List<ParticipanteChamadaDTO> publico_externo
) {
    public record ParticipanteChamadaDTO(
            Integer id_pessoa,
            String nome,
            Boolean compareceu,
            String justificativa
    ) { }
}
