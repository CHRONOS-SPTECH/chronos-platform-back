package chronos.tech.ServiceTest;

import chronos.tech.application.dto.evento.EventoRequestDTO;
import chronos.tech.application.dto.evento.EventoResponseDTO;
import chronos.tech.application.event.EventoCriadoEvent;
import chronos.tech.application.mapper.EventoMapper;
import chronos.tech.application.service.EventoService;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.port.CategoriaAtividadeRepository;
import chronos.tech.domain.port.EventoRepository;
import chronos.tech.domain.port.MatriculaTurmaRepository;
import chronos.tech.domain.port.ParticipacaoRepository;
import chronos.tech.domain.port.SecretariaRepository;
import chronos.tech.domain.port.TipoParticipacaoRepository;
import chronos.tech.domain.port.TurmaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventoServiceTest {
    @Mock private EventoRepository eventos;
    @Mock private CategoriaAtividadeRepository categorias;
    @Mock private SecretariaRepository secretarias;
    @Mock private TurmaRepository turmas;
    @Mock private MatriculaTurmaRepository matriculas;
    @Mock private ParticipacaoRepository participacoes;
    @Mock private TipoParticipacaoRepository tiposParticipacao;
    @Mock private EventoMapper mapper;
    @Mock private ApplicationEventPublisher publisher;
    @InjectMocks private EventoService service;

    @Test
    void criaEventoComRelacionamentosStatusPadraoEPublicaEvento() {
        EventoRequestDTO request = request(List.of(4L, 4L));
        CategoriaAtividade categoria = new CategoriaAtividade();
        Secretaria secretaria = new Secretaria();
        Turma turma = new Turma(); turma.setIdTurma(4);
        Pessoa aluno = new Pessoa(); aluno.setIdPessoa(12);
        TipoParticipacao tipo = new TipoParticipacao();
        MatriculaTurma matricula = new MatriculaTurma(); matricula.setPessoa(aluno);
        Evento model = new Evento();
        when(categorias.findById(2L)).thenReturn(Optional.of(categoria));
        when(secretarias.findById(3L)).thenReturn(Optional.of(secretaria));
        when(turmas.findById(4L)).thenReturn(Optional.of(turma));
        when(tiposParticipacao.findByDescricao("Assistente")).thenReturn(Optional.of(tipo));
        when(matriculas.findByTurmaIdTurma(4)).thenReturn(List.of(matricula));
        when(mapper.toModel(request)).thenReturn(model);
        when(eventos.save(model)).thenAnswer(invocation -> { model.setIdEvento(9); return model; });
        when(mapper.toResponse(model)).thenReturn(response(9));

        var result = service.saveEvento(request);

        assertEquals(9, result.id_evento());
        assertSame(categoria, model.getIdCategoria());
        assertSame(secretaria, model.getIdSecretaria());
        assertEquals(1, model.getTurmas().size());
        assertEquals("Agendado", model.getStatusEvento());
        verify(participacoes, times(1)).save(argThat(participacao ->
                participacao.getId().getIdEvento().equals(9)
                        && participacao.getId().getIdPessoa().equals(12)
                        && participacao.getEvento() == model
                        && participacao.getPessoa() == aluno
                        && participacao.getIdTipoParticipacao() == tipo));
        verify(publisher).publishEvent(any(EventoCriadoEvent.class));
    }

    @Test
    void listaEventosConvertidosEUsaStatusExplicitamenteInformado() {
        Evento first = new Evento(); first.setIdEvento(1); first.setStatusEvento("Publicado");
        Evento second = new Evento(); second.setIdEvento(2); second.setStatusEvento("Cancelado");
        var firstResponse = response(1);
        var secondResponse = response(2);
        when(eventos.findAll()).thenReturn(List.of(first, second));
        when(mapper.toResponse(first)).thenReturn(firstResponse);
        when(mapper.toResponse(second)).thenReturn(secondResponse);

        assertEquals(List.of(firstResponse, secondResponse), service.getAllEventos());
        verify(mapper).toResponse(first);
        verify(mapper).toResponse(second);

        EventoRequestDTO withStatus = new EventoRequestDTO("Evento", LocalDate.now(), LocalTime.of(10, 0),
                LocalTime.of(11, 0), 2L, 3L, null, "Sala", List.of(), true, " Personalizado ");
        Evento model = new Evento();
        model.setStatusEvento(withStatus.status_evento());
        when(categorias.findById(2L)).thenReturn(Optional.of(new CategoriaAtividade()));
        when(secretarias.findById(3L)).thenReturn(Optional.of(new Secretaria()));
        when(mapper.toModel(withStatus)).thenReturn(model);
        when(eventos.save(model)).thenReturn(model);
        when(mapper.toResponse(model)).thenReturn(response(3));
        service.saveEvento(withStatus);
        assertEquals("Personalizado", model.getStatusEvento());
    }

    @Test
    void rejeitaCategoriaSecretariaTurmaEEventoInexistentes() {
        EventoRequestDTO request = request(List.of(4L));
        assertThrows(RuntimeException.class, () -> service.saveEvento(request));
        when(categorias.findById(2L)).thenReturn(Optional.of(new CategoriaAtividade()));
        assertThrows(RuntimeException.class, () -> service.saveEvento(request));
        when(secretarias.findById(3L)).thenReturn(Optional.of(new Secretaria()));
        assertThrows(RuntimeException.class, () -> service.saveEvento(request));
        assertThrows(RuntimeException.class, () -> service.getEvento(99L));
    }

    @Test
    void atualizaRelacionamentosSemPublicarEventoEDeleta() {
        Evento existente = new Evento(); existente.setIdEvento(7);
        CategoriaAtividade categoria = new CategoriaAtividade();
        Secretaria secretaria = new Secretaria();
        EventoRequestDTO request = request(List.of());
        when(eventos.findById(7L)).thenReturn(Optional.of(existente));
        when(categorias.findById(2L)).thenReturn(Optional.of(categoria));
        when(secretarias.findById(3L)).thenReturn(Optional.of(secretaria));
        when(eventos.save(existente)).thenReturn(existente);
        when(mapper.toResponse(existente)).thenReturn(response(7));

        assertEquals(7, service.updateEvento(7L, request).id_evento());
        assertSame(categoria, existente.getIdCategoria());
        service.deletEvento(7L);
        verify(eventos).deleteById(7L);
        verifyNoInteractions(publisher);
    }

    private EventoRequestDTO request(List<Long> turmaIds) {
        return new EventoRequestDTO("Evento", LocalDate.now(), LocalTime.of(10, 0),
                LocalTime.of(11, 0), 2L, 3L, null, "Sala", turmaIds, true, null);
    }

    private EventoResponseDTO response(Integer id) {
        return new EventoResponseDTO(id, "Evento", LocalDate.now(), LocalTime.of(10, 0),
                LocalTime.of(11, 0), 2, 3, null, "Sala", List.of(), true, "Agendado", List.of());
    }
}
