package chronos.tech.application.dto.chamada;

import jakarta.validation.constraints.NotNull;

public record ChamadaAulaRequestDTO(
        @NotNull Long id_aula,
        @NotNull Long id_pessoa,
        Boolean compareceu,
        String justificativa
) {
    public ChamadaAulaRequestDTO(Long id_aula, Long id_pessoa, Boolean compareceu) {
        this(id_aula, id_pessoa, compareceu, null);
    }
}
