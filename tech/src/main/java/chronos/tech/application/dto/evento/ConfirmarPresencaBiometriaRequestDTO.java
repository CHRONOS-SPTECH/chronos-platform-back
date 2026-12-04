package chronos.tech.application.dto.evento;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ConfirmarPresencaBiometriaRequestDTO(
        @NotEmpty @Size(max = 512) List<@NotNull Double> vetorBiometrico
) { }
