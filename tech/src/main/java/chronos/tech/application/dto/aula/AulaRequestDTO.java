package chronos.tech.application.dto.aula;

import chronos.tech.domain.model.enums.StatusAula;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.annotation.JsonFormat;
import chronos.tech.application.util.FlexibleSqlTimeDeserializer;

import java.sql.Time;
import java.time.LocalDateTime;
import java.util.Date;

public record AulaRequestDTO(
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") Date data_aula,
        @JsonDeserialize(using = FlexibleSqlTimeDeserializer.class) Time hora_inicio,
        @JsonDeserialize(using = FlexibleSqlTimeDeserializer.class) Time hora_fim,
        String statusAula,
        LocalDateTime data_criacao_registro,
        @NotNull
        Long id_turma,
        @NotNull
        Long id_tema,
        @NotNull
        Long id_instrutor
) {
}
