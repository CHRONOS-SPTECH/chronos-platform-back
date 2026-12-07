package chronos.tech.ServiceTest;

import chronos.tech.application.port.out.GoogleFormsPort;
import chronos.tech.application.service.InscricaoExternaService;
import chronos.tech.domain.model.classes.Evento;
import chronos.tech.domain.port.EventoRepository;
import chronos.tech.infrastructure.adapter.in.scheduler.ImportarRespostasScheduler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;

class ImportarRespostasSchedulerTest {
    @Test
    void importaRespostasIsolaDuplicatasEFalhasDeLeituraPorEvento() {
        var events = mock(EventoRepository.class);
        var google = mock(GoogleFormsPort.class);
        var registrations = mock(InscricaoExternaService.class);
        var scheduler = new ImportarRespostasScheduler(events, google, registrations);
        var event = new Evento(); event.setIdEvento(1); event.setGoogleFormId("form-1");
        var failedEvent = new Evento(); failedEvent.setIdEvento(2); failedEvent.setGoogleFormId("form-2");
        var first = new GoogleFormsPort.RespostaFormulario("r1", LocalDateTime.now(), "Ana", "ana@test", "1199", true);
        var duplicate = new GoogleFormsPort.RespostaFormulario("r2", LocalDateTime.now(), "Bia", "bia@test", "1188", false);
        var ignored = new GoogleFormsPort.RespostaFormulario("r3", LocalDateTime.now(), "Caio", "caio@test", "1177", false);
        when(events.findComFormularioAberto(any())).thenReturn(List.of(event, failedEvent));
        when(google.buscarRespostas("form-1")).thenReturn(List.of(first, duplicate, ignored));
        when(registrations.registrar(1, first)).thenReturn(true);
        when(registrations.registrar(1, duplicate)).thenThrow(new DataIntegrityViolationException("duplicate"));
        when(registrations.registrar(1, ignored)).thenReturn(false);
        when(google.buscarRespostas("form-2")).thenThrow(new IllegalStateException("temporary API error"));

        scheduler.importar();

        verify(registrations).registrar(1, first);
        verify(registrations).registrar(1, duplicate);
        verify(registrations).registrar(1, ignored);
        verify(google).buscarRespostas("form-2");
    }

    @Test
    void listaVaziaNaoChamaGoogleNemServicoDeInscricao() {
        var events = mock(EventoRepository.class);
        var google = mock(GoogleFormsPort.class);
        var registrations = mock(InscricaoExternaService.class);
        when(events.findComFormularioAberto(any())).thenReturn(List.of());

        new ImportarRespostasScheduler(events, google, registrations).importar();

        verifyNoInteractions(google, registrations);
    }
}
