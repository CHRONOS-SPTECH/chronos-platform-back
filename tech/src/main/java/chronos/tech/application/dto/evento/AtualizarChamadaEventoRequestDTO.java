package chronos.tech.application.dto.evento;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AtualizarChamadaEventoRequestDTO(
        @NotEmpty List<@Valid MarcacaoDTO> participantes
) {
    public record MarcacaoDTO(
            @NotNull Integer id_pessoa,
            @NotNull Boolean compareceu,
            String justificativa
    ) { }
}
