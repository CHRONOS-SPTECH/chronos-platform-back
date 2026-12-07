package chronos.tech.application.port.in;

import java.util.Optional;

public interface FormularioExternoUseCase {
    Optional<String> garantirFormulario(Integer eventoId);
}
