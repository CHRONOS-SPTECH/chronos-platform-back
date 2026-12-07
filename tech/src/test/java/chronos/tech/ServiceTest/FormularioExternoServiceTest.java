package chronos.tech.ServiceTest;

import chronos.tech.application.port.out.GoogleFormsPort;
import chronos.tech.application.service.FormularioExternoService;
import chronos.tech.domain.model.classes.Evento;
import chronos.tech.domain.port.EventoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FormularioExternoServiceTest {
    @Test
    void devolveLinkExistenteSemCriarFormularioNovamente() {
        var google = mock(GoogleFormsPort.class);
        var provider = mock(ObjectProvider.class);
        var events = mock(EventoRepository.class);
        when(provider.getIfAvailable()).thenReturn(google);
        var event = new Evento(); event.setGoogleFormUrl("https://forms.test/existing");
        when(events.findById(3L)).thenReturn(Optional.of(event));

        var result = new FormularioExternoService(provider, events).garantirFormulario(3);

        assertEquals(Optional.of("https://forms.test/existing"), result);
        verifyNoInteractions(google);
        verify(events, never()).salvarFormularioGoogle(anyInt(), anyString(), anyString());
    }

    @Test
    void criaFormularioArmazenaIdsELinkETrataIntegracaoDesligadaOuComFalha() {
        var google = mock(GoogleFormsPort.class);
        var provider = mock(ObjectProvider.class);
        var events = mock(EventoRepository.class);
        when(provider.getIfAvailable()).thenReturn(google);
        var event = new Evento(); event.setTitulo("Mutirão"); event.setDescricao("Inscrição");
        when(events.findById(4L)).thenReturn(Optional.of(event));
        when(google.criarFormularioInscricao("Mutirão", "Inscrição"))
                .thenReturn(new GoogleFormsPort.FormularioCriado("form-4", "https://forms.test/4"));

        assertEquals(Optional.of("https://forms.test/4"),
                new FormularioExternoService(provider, events).garantirFormulario(4));
        verify(events).salvarFormularioGoogle(4, "form-4", "https://forms.test/4");

        when(provider.getIfAvailable()).thenReturn(null);
        assertTrue(new FormularioExternoService(provider, events).garantirFormulario(5).isEmpty());

        when(provider.getIfAvailable()).thenReturn(google);
        when(events.findById(6L)).thenReturn(Optional.empty());
        assertTrue(new FormularioExternoService(provider, events).garantirFormulario(6).isEmpty());
        verify(google, times(1)).criarFormularioInscricao(anyString(), anyString());
    }
}
