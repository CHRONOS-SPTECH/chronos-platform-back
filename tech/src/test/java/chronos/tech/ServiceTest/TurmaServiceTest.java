package chronos.tech.ServiceTest;

import chronos.tech.application.dto.turma.TurmaRequestDTO;
import chronos.tech.application.dto.pessoa.AlunoComPresencaResponseDTO;
import chronos.tech.application.dto.turma.TurmaDeletadaResponseDTO;
import chronos.tech.application.dto.turma.TurmaResponseDTO;
import chronos.tech.application.mapper.TurmaMapper;
import chronos.tech.application.service.TurmaService;
import chronos.tech.application.service.FormacaoTurmaService;
import chronos.tech.application.service.TurmaDetalhesService;
import chronos.tech.domain.model.classes.ChamadaAula;
import chronos.tech.domain.model.classes.MatriculaTurma;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.Turma;
import chronos.tech.domain.model.enums.StatusTurma;
import chronos.tech.domain.port.ChamadaAulaRepository;
import chronos.tech.domain.port.MatriculaTurmaRepository;
import chronos.tech.domain.port.TurmaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TurmaServiceTest {

    @Mock
    private TurmaRepository repository;

    @Mock
    private TurmaMapper mapper;

    @Mock
    private MatriculaTurmaRepository matriculaTurmaRepository;

    @Mock
    private ChamadaAulaRepository chamadaAulaRepository;

    @Mock private FormacaoTurmaService formacaoTurmaService;
    @Mock private TurmaDetalhesService turmaDetalhesService;

    @InjectMocks
    private TurmaService service;

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Sao_Paulo");

    @Test
    void deveRetornarTodasAsTurmas() {

        Turma turma = new Turma();
        turma.setNomeTurma("Turma Aristóteles");
        turma.setStatusTurma(StatusTurma.EM_ANDAMENTO);

        TurmaResponseDTO responseDTO = new TurmaResponseDTO(1, "Turma Aristóteles", LocalDate.of(2025, 1, 10), null, StatusTurma.EM_ANDAMENTO, 0.0);

        when(repository.findAll()).thenReturn(List.of(turma));
        when(mapper.toResponse(turma)).thenReturn(responseDTO);

        List<TurmaResponseDTO> resultado = service.getAllTurmas();

        assertEquals(1, resultado.size());
        assertEquals("Turma Aristóteles", resultado.get(0).nome_turma());

        verify(repository).findAll();
        verify(mapper).toResponse(turma);
    }

    @Test
    void deveRetornarTurmaPorId() {

        Long id = 1L;

        Turma turma = new Turma();

        TurmaResponseDTO responseDTO = new TurmaResponseDTO(1, "Turma Aristóteles", LocalDate.of(2025, 1, 10), null, StatusTurma.EM_ANDAMENTO, 0.0);

        when(repository.findById(id)).thenReturn(Optional.of(turma));
        when(mapper.toResponse(turma)).thenReturn(responseDTO);

        TurmaResponseDTO resultado = service.getTurma(id);

        assertEquals(1, resultado.id_turma());
        assertEquals("Turma Aristóteles", resultado.nome_turma());
        assertEquals(StatusTurma.EM_ANDAMENTO, resultado.status_turma());

        verify(repository).findById(id);
        verify(mapper).toResponse(turma);
    }

    @Test
    void deveLancarExcecaoQuandoTurmaNaoEncontrada() {

        Long id = 1L;

        when(repository.findById(id)).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(RuntimeException.class, () -> service.getTurma(id));

        assertTrue(exception.getMessage().contains("Turma não encontrada"));

        verify(repository).findById(id);
    }

    @Test
    void deveSalvarTurma() {

        TurmaRequestDTO requestDTO = new TurmaRequestDTO("Turma Aristóteles", LocalDate.of(2025, 1, 10), null, StatusTurma.NAO_INICIADA);

        Turma turma = new Turma();
        turma.setNomeTurma("Turma Aristóteles");
        turma.setStatusTurma(StatusTurma.NAO_INICIADA);

        Turma turmaSalva = new Turma();
        turmaSalva.setIdTurma(1);
        turmaSalva.setNomeTurma("Turma Aristóteles");
        turmaSalva.setStatusTurma(StatusTurma.NAO_INICIADA);

        TurmaResponseDTO responseDTO = new TurmaResponseDTO(1, "Turma Aristóteles", LocalDate.of(2025, 1, 10), null, StatusTurma.NAO_INICIADA, 0.0);

        when(mapper.toModel(requestDTO)).thenReturn(turma);
        when(repository.save(turma)).thenReturn(turmaSalva);
        when(mapper.toResponse(turmaSalva)).thenReturn(responseDTO);

        TurmaResponseDTO resultado = service.saveTurma(requestDTO);

        assertNotNull(resultado);
        assertEquals(1, resultado.id_turma());
        assertEquals(StatusTurma.NAO_INICIADA, resultado.status_turma());

        verify(mapper).toModel(requestDTO);
        verify(repository).save(turma);
        verify(mapper).toResponse(turmaSalva);
    }


    @Test
    void deveAtualizarTurma() {

        Long id = 1L;

        Turma turmaExistente = new Turma();
        turmaExistente.setIdTurma(1);
        turmaExistente.setNomeTurma("Turma Antiga");
        turmaExistente.setStatusTurma(StatusTurma.NAO_INICIADA);

        TurmaRequestDTO requestDTO = new TurmaRequestDTO("Turma Atualizada", LocalDate.now(BUSINESS_ZONE), null, null);

        TurmaResponseDTO responseDTO = new TurmaResponseDTO(1, "Turma Atualizada", LocalDate.now(BUSINESS_ZONE), null, StatusTurma.NAO_INICIADA, 0.0);

        when(repository.findById(id)).thenReturn(Optional.of(turmaExistente));
        when(repository.save(turmaExistente)).thenReturn(turmaExistente);
        when(mapper.toResponse(turmaExistente)).thenReturn(responseDTO);

        TurmaResponseDTO resultado = service.updateTurma(id, requestDTO);

        assertEquals("Turma Atualizada", resultado.nome_turma());
        assertEquals(StatusTurma.NAO_INICIADA, resultado.status_turma());

        verify(repository).findById(id);
        verify(mapper).updateFromDto(requestDTO, turmaExistente);
        verify(repository).save(turmaExistente);
        verify(mapper).toResponse(turmaExistente);
    }

    @Test
    void deveLancarExcecaoAoAtualizarTurmaInexistente() {

        Long id = 1L;

        TurmaRequestDTO requestDTO = new TurmaRequestDTO("Turma Atualizada", LocalDate.now(BUSINESS_ZONE), null, StatusTurma.EM_ANDAMENTO);

        when(repository.findById(id)).thenReturn(Optional.empty());

        RuntimeException exception = assertThrows(RuntimeException.class, () -> service.updateTurma(id, requestDTO));

        assertTrue(exception.getMessage().contains("Turma não encontrada"));

        verify(repository).findById(id);
        verify(repository, never()).save(any());
    }

    @Test
    void deveExcluirTurma() {

        Long id = 1L;

        Turma turma = new Turma();
        turma.setIdTurma(1);
        turma.setStatusTurma(StatusTurma.EM_ANDAMENTO);

        when(repository.findById(id)).thenReturn(Optional.of(turma));

        TurmaDeletadaResponseDTO resultado = service.deleteTurma(id);

        assertEquals("Turma desativada com sucesso", resultado.mensagem());

        assertEquals(id, resultado.id());

        assertEquals(StatusTurma.INATIVA, resultado.status_turma());

        verify(repository).findById(id);
        verify(repository).save(turma);
    }

    @Test
    void deveRetornarAlunosComPercentualPresenca() {
        Integer turmaId = 1;
        Turma turma = new Turma();
        turma.setIdTurma(turmaId);
        Pessoa pessoa = new Pessoa();
        pessoa.setIdPessoa(10);
        pessoa.setNome("João Silva");
        pessoa.setCpf("12345678900");
        pessoa.setGenero("Masculino");
        pessoa.setEmail("joao@email.com");
        MatriculaTurma matricula = new MatriculaTurma();
        matricula.setPessoa(pessoa);
        ChamadaAula presente = new ChamadaAula();
        presente.setPessoa(pessoa);
        presente.setCompareceu(true);
        ChamadaAula falta = new ChamadaAula();
        falta.setPessoa(pessoa);
        falta.setCompareceu(false);
        PageRequest pageable = PageRequest.of(0, 20);
        when(repository.findById(1L)).thenReturn(Optional.of(turma));
        when(matriculaTurmaRepository.findByTurmaIdTurma(eq(turmaId), any())).thenReturn(new PageImpl<>(List.of(matricula), pageable, 1));
        when(chamadaAulaRepository.findByPessoaIdPessoaInAndAulaTurmaIdTurma(List.of(10), turmaId)).thenReturn(List.of(presente, falta));
        Page<AlunoComPresencaResponseDTO> resultado = service.getAlunosDaTurmaComPresenca(turmaId, pageable);
        assertEquals(1, resultado.getTotalElements());
        assertEquals("João Silva", resultado.getContent().get(0).nome());
        assertEquals(50.0, resultado.getContent().get(0).percentual_presenca());
    }

    @Test
    void deveRetornarPaginaVaziaQuandoTurmaNaoPossuiMatriculas() {
        Integer turmaId = 1;
        Turma turma = new Turma();
        turma.setIdTurma(turmaId);
        PageRequest pageable = PageRequest.of(0, 20);
        when(repository.findById(1L)).thenReturn(Optional.of(turma));
        when(matriculaTurmaRepository.findByTurmaIdTurma(eq(turmaId), any())).thenReturn(Page.empty(pageable));
        Page<AlunoComPresencaResponseDTO> resultado = service.getAlunosDaTurmaComPresenca(turmaId, pageable);
        assertTrue(resultado.isEmpty());
        verify(chamadaAulaRepository).findByPessoaIdPessoaInAndAulaTurmaIdTurma(List.of(), turmaId);
    }

    @Test
    void iniciaEEncerraTurmaPeloFluxoComPendenciasDeFormacao() {
        Turma turma = new Turma(); turma.setIdTurma(10); turma.setNomeTurma("Turma ciclo");
        turma.setStatusTurma(StatusTurma.NAO_INICIADA); turma.setDataInicio(LocalDate.now(BUSINESS_ZONE).minusDays(1));
        when(repository.findById(10L)).thenReturn(Optional.of(turma));
        when(repository.save(turma)).thenReturn(turma);

        assertEquals(StatusTurma.EM_ANDAMENTO, service.iniciarTurma(10L).status_turma());
        assertEquals(StatusTurma.CONCLUIDA, service.encerrarTurma(10L).status_turma());
        assertEquals(LocalDate.now(BUSINESS_ZONE), turma.getDataEncerramento());
        verify(formacaoTurmaService).criarPendencias(turma);
    }

    @Test
    void bloqueiaTransicoesInvalidasDeTurma() {
        Turma turma = new Turma(); turma.setIdTurma(11); turma.setStatusTurma(StatusTurma.CONCLUIDA);
        when(repository.findById(11L)).thenReturn(Optional.of(turma));
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.deleteTurma(11L));
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.iniciarTurma(11L));
        turma.setStatusTurma(StatusTurma.NAO_INICIADA);
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.encerrarTurma(11L));
        turma.setStatusTurma(StatusTurma.CONCLUIDA);
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.getAlunosDisponiveis(11L, PageRequest.of(0, 10)));
    }

    @Test
    void listaAlunosDisponiveisParaMatricula() {
        Turma turma = new Turma(); turma.setIdTurma(12); turma.setStatusTurma(StatusTurma.EM_ANDAMENTO);
        Pessoa pessoa = new Pessoa(); pessoa.setIdPessoa(7); pessoa.setNome("Lia"); pessoa.setEmail("lia@teste.com");
        pessoa.setTelefone("11999999999");
        var vinculo = new chronos.tech.domain.model.classes.TipoVinculo(); vinculo.setNome_vinculo("Membro");
        pessoa.setTipoVinculo(vinculo);
        when(repository.findById(12L)).thenReturn(Optional.of(turma));
        when(matriculaTurmaRepository.findAlunosDisponiveis(eq(12), any())).thenReturn(new PageImpl<>(List.of(pessoa)));

        var result = service.getAlunosDisponiveis(12L, PageRequest.of(0, 20));

        assertEquals(1, result.getTotalElements());
        assertEquals("Lia", result.getContent().get(0).nome());
        assertEquals("Membro", result.getContent().get(0).tipo_vinculo());
    }

    @Test
    void impedeCriacaoDuplicadaDatasInvertidasEStatusFinalDireto() {
        var duplicate = new TurmaRequestDTO(" Turma A ", LocalDate.now(BUSINESS_ZONE), null, StatusTurma.NAO_INICIADA);
        when(repository.existsByNomeTurmaIgnoreCase("Turma A")).thenReturn(true);
        assertEquals(409, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.saveTurma(duplicate)).getStatusCode().value());

        when(repository.existsByNomeTurmaIgnoreCase("Turma A")).thenReturn(false);
        var invalidDates = new TurmaRequestDTO("Turma A", LocalDate.of(2026, 6, 10),
                LocalDate.of(2026, 6, 9), StatusTurma.NAO_INICIADA);
        assertEquals(400, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.saveTurma(invalidDates)).getStatusCode().value());
        var closed = new TurmaRequestDTO("Turma A", null, null, StatusTurma.CONCLUIDA);
        assertEquals(400, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.saveTurma(closed)).getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void impedeMudancaDeNomeDuplicadoOuStatusForaDoFluxoEListaAlunosAtivosInativos() {
        Turma turma = new Turma(); turma.setIdTurma(14); turma.setNomeTurma("Original");
        turma.setStatusTurma(StatusTurma.EM_ANDAMENTO);
        when(repository.findById(14L)).thenReturn(Optional.of(turma));
        when(repository.existsByNomeTurmaIgnoreCaseAndIdTurmaNot("Duplicada", 14)).thenReturn(true);
        var duplicate = new TurmaRequestDTO("Duplicada", null, null, null);
        assertEquals(409, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.updateTurma(14L, duplicate)).getStatusCode().value());
        var statusChange = new TurmaRequestDTO(null, null, null, StatusTurma.CONCLUIDA);
        assertEquals(400, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.updateTurma(14L, statusChange)).getStatusCode().value());

        Pessoa active = new Pessoa(); active.setIdPessoa(5); active.setNome("Ana"); active.setEmail("ana@teste.com");
        Pessoa inactive = new Pessoa(); inactive.setIdPessoa(6); inactive.setNome("Bia");
        inactive.setEmail("bia@teste.com"); inactive.setDataSaida(LocalDate.now(BUSINESS_ZONE));
        MatriculaTurma m1 = new MatriculaTurma(); m1.setPessoa(active);
        MatriculaTurma m2 = new MatriculaTurma(); m2.setPessoa(inactive);
        var pageable = PageRequest.of(0, 10);
        when(matriculaTurmaRepository.findByTurmaIdTurma(14, pageable))
                .thenReturn(new PageImpl<>(List.of(m1, m2), pageable, 2));
        var roster = service.getAlunosByTurma(14L, pageable);
        assertEquals(2, roster.total_alunos());
        assertEquals("Ativo", roster.alunos().get(0).status_pessoa());
        assertEquals("Inativo", roster.alunos().get(1).status_pessoa());
    }
}
