package chronos.tech.ServiceTest;

import chronos.tech.application.dto.notification.EventoEmailData;
import chronos.tech.application.event.EventoCriadoEvent;
import chronos.tech.application.port.in.FormularioExternoUseCase;
import chronos.tech.application.port.out.EmailNotificationPort;
import chronos.tech.application.service.EventoEmailTemplateRenderer;
import chronos.tech.application.service.EventoNotificationDataService;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.port.*;
import chronos.tech.infrastructure.adapter.in.event.EventoCriadoNotificationListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventoNotificationFlowTest {
    @Mock private EventoRepository eventos;
    @Mock private MatriculaTurmaRepository matriculas;
    @Mock private PessoaRepository pessoas;
    @Mock private EmailNotificationPort email;
    @Mock private FormularioExternoUseCase formulario;

    @Test
    void carregaDestinatariosInternosEExternosConformeConfiguracaoDoEvento() {
        Evento evento = evento(true);
        Turma turma = new Turma(); turma.setIdTurma(5); evento.setTurmas(Set.of(turma));
        EventoDestinatario internal = new EventoDestinatario("Aluno", "a@x.com");
        EventoDestinatario external = new EventoDestinatario("Visitante", "v@x.com");
        when(eventos.findById(1L)).thenReturn(Optional.of(evento));
        when(matriculas.findDestinatariosAtivosEmTurmasIniciadas(eq(List.of(5)), any())).thenReturn(List.of(internal));
        when(pessoas.findPublicoExternoAtivoSemMatricula()).thenReturn(List.of(external));

        EventoEmailData data = new EventoNotificationDataService(eventos, matriculas, pessoas).carregarDados(1);

        assertEquals(List.of(internal), data.destinatarios());
        assertEquals(List.of(external), data.destinatariosExternos());
        evento.setIncluirPublicoExterno(false);
        when(matriculas.findDestinatariosAtivosEmTurmasIniciadas(eq(List.of(5)), any())).thenReturn(List.of());
        assertTrue(new EventoNotificationDataService(eventos, matriculas, pessoas).carregarDados(1)
                .destinatariosExternos().isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> new EventoNotificationDataService(eventos, matriculas, pessoas).carregarDados(99));
    }

    @Test
    void renderizaEmailEscapadoComCamposPadraoELinkOpcional() {
        EventoEmailTemplateRenderer renderer = new EventoEmailTemplateRenderer();
        EventoEmailData data = new EventoEmailData(1, "<Encontro>", null, false, List.of(), null,
                LocalDate.of(2026, 12, 7), LocalTime.of(9, 30), LocalTime.of(11, 0), List.of());

        String html = renderer.render(data, "<Ana>", "https://evento.test/?a=1&b=2");

        assertTrue(html.contains("&lt;Encontro&gt;"));
        assertTrue(html.contains("&lt;Ana&gt;"));
        assertTrue(html.contains("Mais"));
        assertTrue(html.contains("Local:"));
        assertTrue(html.contains("https://evento.test/?a=1&amp;b=2"));
        assertFalse(renderer.render(data, "Ana").contains("Fazer minha inscrição"));
    }

    @Test
    void listenerEnfileiraPublicoInternoEExternoEIsolaFalhaPorDestinatario() {
        EventoEmailData data = new EventoEmailData(1, "Evento", "Descrição", true,
                List.of(new EventoDestinatario("Externo", "x@x.com")), "Sala",
                LocalDate.now(), LocalTime.NOON, LocalTime.NOON.plusHours(1),
                List.of(new EventoDestinatario("Aluno", "a@x.com")));
        EventoNotificationDataService dataService = mock(EventoNotificationDataService.class);
        EventoEmailTemplateRenderer renderer = mock(EventoEmailTemplateRenderer.class);
        when(dataService.carregarDados(1)).thenReturn(data);
        when(formulario.garantirFormulario(1)).thenReturn(Optional.of("https://form"));
        when(renderer.render(data, "Aluno", null)).thenReturn("html aluno");
        when(renderer.render(data, "Externo", "https://form")).thenThrow(new RuntimeException("render error"));

        new EventoCriadoNotificationListener(dataService, renderer, email, formulario)
                .aoCriarEvento(new EventoCriadoEvent(1));

        verify(email).enqueue("evento-1", "a@x.com", "Novo evento: Evento", "html aluno");
        verify(email, never()).enqueue(eq("evento-1"), eq("x@x.com"), anyString(), anyString());
    }

    private Evento evento(boolean external) {
        Evento evento = new Evento(); evento.setIdEvento(1); evento.setTitulo("Evento");
        evento.setDescricao("Descrição"); evento.setIncluirPublicoExterno(external);
        evento.setLocalEvento("Sala"); evento.setDataEvento(LocalDate.now());
        evento.setHoraInicioEvento(LocalTime.NOON); evento.setHoraFimEventos(LocalTime.NOON.plusHours(1));
        return evento;
    }
}
