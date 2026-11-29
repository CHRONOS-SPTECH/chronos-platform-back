package chronos.tech.application.dto.aula;

import java.io.Serializable;

import chronos.tech.domain.model.enums.StatusAula;

import java.sql.Time;
import java.time.LocalDateTime;
import java.util.Date;

public record AulaResponseDTO(
        Integer id_aula,
        Date data_aula,
        Time hora_inicio,
        Time hora_fim,
        StatusAula statusAula,
        LocalDateTime data_criacao_registro,
        Long id_turma,
        Long id_tema,
        Long id_instrutor
) implements Serializable {
}
