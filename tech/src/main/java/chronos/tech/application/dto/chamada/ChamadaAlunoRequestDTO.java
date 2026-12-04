package chronos.tech.application.dto.chamada;

import jakarta.validation.constraints.NotNull;

public record ChamadaAlunoRequestDTO(
        @NotNull Long id_pessoa,
        @NotNull Boolean compareceu,
        String justificativa
) {
    public ChamadaAlunoRequestDTO(Long id_pessoa, Boolean compareceu) {
        this(id_pessoa, compareceu, null);
    }
}
