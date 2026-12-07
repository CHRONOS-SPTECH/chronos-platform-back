package chronos.tech.application.port.in;

import chronos.tech.application.dto.evento.AtualizarChamadaEventoRequestDTO;
import chronos.tech.application.dto.evento.ConfirmarPresencaBiometriaRequestDTO;
import chronos.tech.application.dto.evento.ConfirmarPresencaBiometriaResponseDTO;
import chronos.tech.application.dto.evento.EventoChamadaResponseDTO;

public interface ChamadaEventoUseCase {
    EventoChamadaResponseDTO getChamada(Integer eventoId);

    EventoChamadaResponseDTO atualizarChamada(Integer eventoId, AtualizarChamadaEventoRequestDTO request);

    ConfirmarPresencaBiometriaResponseDTO confirmarPresencaBiometria(
            Integer eventoId, ConfirmarPresencaBiometriaRequestDTO request);
}
