package chronos.tech.application.service;

import chronos.tech.application.dto.evento.EventoRequestDTO;
import chronos.tech.application.dto.evento.EventoResponseDTO;
import chronos.tech.application.event.EventoCriadoEvent;
import chronos.tech.application.mapper.EventoMapper;
import chronos.tech.application.port.in.EventoUseCase;
import chronos.tech.domain.model.classes.CategoriaAtividade;
import chronos.tech.domain.model.classes.Evento;
import chronos.tech.domain.model.classes.MatriculaTurma;
import chronos.tech.domain.model.classes.ParticipacaoEvento;
import chronos.tech.domain.model.classes.Secretaria;
import chronos.tech.domain.model.classes.TipoParticipacao;
import chronos.tech.domain.model.classes.Turma;
import chronos.tech.domain.model.classes.compostas.ParticipacaoEventoId;
import chronos.tech.domain.port.CategoriaAtividadeRepository;
import chronos.tech.domain.port.EventoRepository;
import chronos.tech.domain.port.MatriculaTurmaRepository;
import chronos.tech.domain.port.ParticipacaoRepository;
import chronos.tech.domain.port.SecretariaRepository;
import chronos.tech.domain.port.TipoParticipacaoRepository;
import chronos.tech.domain.port.TurmaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class EventoService implements EventoUseCase {

    private final EventoRepository repository;
    private final CategoriaAtividadeRepository categoriaRepository;
    private final SecretariaRepository secretariaRepository;
    private final TurmaRepository turmaRepository;
    private final MatriculaTurmaRepository matriculaTurmaRepository;
    private final ParticipacaoRepository participacaoRepository;
    private final TipoParticipacaoRepository tipoParticipacaoRepository;
    private final EventoMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<EventoResponseDTO> getAllEventos() {
        return repository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public EventoResponseDTO getEvento(Long id) {
        Evento evento = repository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Evento não encontrado com o ID: " + id
                        ));

        return mapper.toResponse(evento);
    }

    @Override
    public EventoResponseDTO saveEvento(EventoRequestDTO dto) {
        CategoriaAtividade categoria =
                categoriaRepository.findById(dto.id_categoria())
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Categoria não encontrada com o ID: "
                                                + dto.id_categoria()
                                ));

        Secretaria secretaria =
                secretariaRepository.findById(dto.id_secretaria())
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Secretaria não encontrada com o ID: "
                                                + dto.id_secretaria()
                                ));

        Evento evento = mapper.toModel(dto);

        evento.setIdCategoria(categoria);
        evento.setIdSecretaria(secretaria);
        evento.setTurmas(buscarTurmas(dto.id_turmas()));
        evento.setIncluirPublicoExterno(dto.incluir_publico_externo());

        if (evento.getStatusEvento() == null || evento.getStatusEvento().isBlank()) {
            evento.setStatusEvento("Agendado");
        }

        Evento salvo = repository.save(evento);

        registrarAlunosDasTurmas(salvo);

        eventPublisher.publishEvent(new EventoCriadoEvent(salvo.getIdEvento()));

        return mapper.toResponse(salvo);
    }

    @Override
    public EventoResponseDTO updateEvento(
            Long id,
            EventoRequestDTO dto
    ) {
        Evento eventoExistente = repository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Evento não encontrado com o ID: " + id
                        ));

        CategoriaAtividade categoria =
                categoriaRepository.findById(dto.id_categoria())
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Categoria não encontrada com o ID: "
                                                + dto.id_categoria()
                                ));

        Secretaria secretaria =
                secretariaRepository.findById(dto.id_secretaria())
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Secretaria não encontrada com o ID: "
                                                + dto.id_secretaria()
                                ));

        mapper.updateFromDto(dto, eventoExistente);

        eventoExistente.setIdCategoria(categoria);
        eventoExistente.setIdSecretaria(secretaria);
        eventoExistente.setTurmas(buscarTurmas(dto.id_turmas()));
        eventoExistente.setIncluirPublicoExterno(dto.incluir_publico_externo());

        Evento atualizado = repository.save(eventoExistente);

        return mapper.toResponse(atualizado);
    }

    @Override
    public void deletEvento(Long id) {
        repository.deleteById(id);
    }

    private java.util.Set<Turma> buscarTurmas(List<Long> ids) {
        return ids.stream()
                .distinct()
                .map(id -> turmaRepository.findById(id)
                        .orElseThrow(() -> new RuntimeException("Turma não encontrada com o ID: " + id)))
                .collect(java.util.stream.Collectors.toSet());
    }

    private void registrarAlunosDasTurmas(Evento evento) {
        if (evento.getTurmas() == null || evento.getTurmas().isEmpty()) return;

        TipoParticipacao tipoParticipacao = tipoParticipacaoRepository.findByDescricao("Assistente")
                .orElseThrow(() -> new IllegalStateException("Tipo de participação 'Assistente' não existe"));

        evento.getTurmas().stream()
                .flatMap(turma -> matriculaTurmaRepository.findByTurmaIdTurma(turma.getIdTurma()).stream())
                .map(MatriculaTurma::getPessoa)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toMap(
                        pessoa -> pessoa.getIdPessoa(),
                        pessoa -> pessoa,
                        (primeira, duplicada) -> primeira
                ))
                .values()
                .forEach(pessoa -> {
                    ParticipacaoEvento participacao = new ParticipacaoEvento();
                    participacao.setId(new ParticipacaoEventoId(evento.getIdEvento(), pessoa.getIdPessoa()));
                    participacao.setEvento(evento);
                    participacao.setPessoa(pessoa);
                    participacao.setIdTipoParticipacao(tipoParticipacao);
                    participacao.setCompareceu(null);
                    participacaoRepository.save(participacao);
                });
    }
}
