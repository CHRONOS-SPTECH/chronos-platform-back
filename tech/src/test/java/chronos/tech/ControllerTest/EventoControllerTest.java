package chronos.tech.ControllerTest;

import chronos.tech.application.dto.evento.*;
import chronos.tech.application.port.in.ChamadaEventoUseCase;
import chronos.tech.application.port.in.EventoUseCase;
import chronos.tech.application.port.in.FormularioExternoUseCase;
import chronos.tech.infrastructure.web.EventoController;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EventoControllerTest {
    @Test
    void delegaLeituraEscritaChamadaEBiometriaComStatusHttpCorretos() {
        var eventos = mock(EventoUseCase.class);
        var formulario = mock(FormularioExternoUseCase.class);
        var chamada = mock(ChamadaEventoUseCase.class);
        var controller = new EventoController(eventos, formulario, chamada);
        var dto = new EventoResponseDTO(5, "Encontro", LocalDate.of(2026, 12, 7), LocalTime.of(9, 0),
                LocalTime.of(10, 0), 1, 2, "Descrição", "Centro", List.of(), false, "Agendado", List.of());
        var request = new EventoRequestDTO("Encontro", LocalDate.of(2026, 12, 7), LocalTime.of(9, 0),
                LocalTime.of(10, 0), 1L, 2L, "Descrição", "Centro", List.of(), false, "Agendado");
        when(eventos.getAllEventos()).thenReturn(List.of(dto));
        when(eventos.getEvento(5L)).thenReturn(dto);
        when(eventos.saveEvento(request)).thenReturn(dto);
        when(eventos.updateEvento(5L, request)).thenReturn(dto);
        when(chamada.getChamada(5)).thenReturn(new EventoChamadaResponseDTO(5, dto.data_evento(), true, List.of(), List.of()));
        var updateCall = new AtualizarChamadaEventoRequestDTO(List.of(
                new AtualizarChamadaEventoRequestDTO.MarcacaoDTO(8, true, null)));
        var updatedCall = new EventoChamadaResponseDTO(5, dto.data_evento(), true, List.of(), List.of());
        when(chamada.atualizarChamada(5, updateCall)).thenReturn(updatedCall);
        var biometricRequest = new ConfirmarPresencaBiometriaRequestDTO(List.of(0.1, 0.2));
        var biometricResponse = new ConfirmarPresencaBiometriaResponseDTO(true, 8, "Ana", 0.97, 0.8, true, null);
        when(chamada.confirmarPresencaBiometria(5, biometricRequest)).thenReturn(biometricResponse);

        assertEquals(List.of(dto), controller.allEventos().getBody());
        assertSame(dto, controller.getEvento(5L).getBody());
        assertEquals(201, controller.saveEvento(request).getStatusCode().value());
        assertSame(dto, controller.updateEvento(5L, request).getBody());
        assertEquals(200, controller.getChamada(5).getStatusCode().value());
        assertSame(updatedCall, controller.atualizarChamada(5, updateCall).getBody());
        assertSame(biometricResponse, controller.confirmarPresencaBiometria(5, biometricRequest).getBody());
        assertEquals(200, controller.deleteEvento(5L).getStatusCode().value());
        verify(eventos).deletEvento(5L);
    }

    @Test
    void formularioExternoRetornaUrlOuIndisponibilidadeConformeServico() {
        var eventos = mock(EventoUseCase.class);
        var formulario = mock(FormularioExternoUseCase.class);
        var chamada = mock(ChamadaEventoUseCase.class);
        var controller = new EventoController(eventos, formulario, chamada);
        when(formulario.garantirFormulario(7)).thenReturn(Optional.of("https://forms.test/f/7"));
        var success = controller.gerarFormularioExterno(7);
        assertEquals(200, success.getStatusCode().value());
        assertEquals("https://forms.test/f/7", success.getBody().get("google_form_url"));

        when(formulario.garantirFormulario(8)).thenReturn(Optional.empty());
        assertEquals(503, controller.gerarFormularioExterno(8).getStatusCode().value());
    }
}
