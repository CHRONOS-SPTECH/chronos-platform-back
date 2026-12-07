package chronos.tech.ServiceTest;

import chronos.tech.application.dto.aula.AulaComTemaEMateriaComInstrutorResponseDTO;
import chronos.tech.application.dto.aula.AulaComTemaEMateriaResponseDTO;
import chronos.tech.application.dto.aula.AulaResponseDTO;
import chronos.tech.application.dto.cadastro.MateriaResponseDTO;
import chronos.tech.application.dto.cadastro.TemaAulaResponseDTO;
import chronos.tech.application.dto.pessoa.PessoaResumidoResponseDTO;
import chronos.tech.application.dto.turma.TurmaResponseDTO;

import chronos.tech.application.dto.aula.AulaRequestDTO;
import chronos.tech.application.dto.aula.MovimentacaoAulaDTO;
import chronos.tech.application.dto.importacao.RelatorioImportacaoResponseDTO;
import chronos.tech.domain.model.enums.StatusAula;
import chronos.tech.application.mapper.*;
import chronos.tech.application.service.AulaService;
import chronos.tech.domain.model.classes.Aula;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.TemaAula;
import chronos.tech.domain.model.classes.Turma;
import chronos.tech.domain.port.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Date;
import java.sql.Time;
import java.util.List;
import java.util.Optional;
import java.io.ByteArrayOutputStream;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AulaServiceTest {

    @Mock
    private AulaRepository repository;

    @Mock
    private AulaMapper mapper;

    @Mock
    private MatriculaTurmaRepository matriculaTurmaRepository;

    @Mock
    private ChamadaAulaRepository chamadaAulaRepository;

    @Mock
    private TemaAulaMapper temaMapper;

    @Mock
    private MateriaMapper materiaMapper;

    @Mock
    private TurmaRepository turmaRepository;

    @Mock
    private PessoaRepository pessoaRepository;

    @Mock
    private TemaAulaRepository temaAulaRepository;

    @Mock
    private PessoaMapper pessoaMapper;

    @InjectMocks
    private AulaService service;

    @Mock
    private TurmaMapper turmaMapper;

    private Aula aula;
    private AulaResponseDTO responseDTO;
    private TurmaResponseDTO turmaResponseDTO;

    @BeforeEach
    void setup() {
        aula = new Aula();
        aula.setIdAula(1);

        responseDTO = new AulaResponseDTO(
                1,
                null,
                null,
                null,
                null,
                null,
                1L,
                1L,
                1L
        );
    }

    @Test
    void deveRetornarAulaQuandoIdExistir() {

        when(repository.findById(1))
                .thenReturn(Optional.of(aula));

        when(mapper.toResponse(aula))
                .thenReturn(responseDTO);

        AulaResponseDTO resultado = service.getAula(1);

        assertNotNull(resultado);
        assertEquals(1, resultado.id_aula());

        verify(repository).findById(1);
        verify(mapper).toResponse(aula);
    }

    @Test
    void deveLancarExcecaoQuandoAulaNaoExistir() {

        when(repository.findById(1))
                .thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> service.getAula(1)
        );

        assertEquals("Aula nao encontrada: 1", ex.getMessage());
    }

    @Test
    void deveSalvarAula() {

        AulaRequestDTO request = mock(AulaRequestDTO.class);

        when(mapper.toModel(request))
                .thenReturn(aula);

        when(repository.save(aula))
                .thenReturn(aula);

        when(mapper.toResponse(aula))
                .thenReturn(responseDTO);

        AulaResponseDTO resultado = service.saveAula(request);

        assertNotNull(resultado);

        verify(repository).save(aula);
    }

    @Test
    void deveAtualizarAula() {

        AulaRequestDTO request = mock(AulaRequestDTO.class);

        when(repository.findById(1))
                .thenReturn(Optional.of(aula));

        when(repository.save(aula))
                .thenReturn(aula);

        when(mapper.toResponse(aula))
                .thenReturn(responseDTO);

        AulaResponseDTO resultado = service.updateAula(1, request);

        assertNotNull(resultado);

        verify(mapper).updateFromDto(request, aula);
        verify(repository).save(aula);
    }

    @Test
    void deveExcluirAula() {

        service.deleteAula(1);

        verify(repository).deleteById(1);
    }

    @Test
    void deveRetornarListaDeAulas() {

        when(repository.findAll())
                .thenReturn(List.of(aula));

        when(mapper.toResponse(aula))
                .thenReturn(responseDTO);

        List<AulaResponseDTO> resultado = service.getAllAulas();

        assertEquals(1, resultado.size());

        verify(repository).findAll();
    }

    @Test
    void deveRetornarAulasDoDia() {

        TemaAula tema = mock(TemaAula.class);

        aula.setTema(tema);

        when(repository.findByDataAulaAndInstrutorIdPessoa(any(), eq(1)))
                .thenReturn(List.of(aula));

        when(chamadaAulaRepository.existsByAula(aula))
                .thenReturn(true);

        when(mapper.toResponse(aula))
                .thenReturn(responseDTO);

        when(temaMapper.toResponse(any()))
                .thenReturn(mock(TemaAulaResponseDTO.class));

        when(materiaMapper.toResponse(any()))
                .thenReturn(mock(MateriaResponseDTO.class));

        List<AulaComTemaEMateriaResponseDTO> resultado =
                service.getAulasDoDia(Date.valueOf("2025-06-01"), 1);

        assertEquals(1, resultado.size());
        assertTrue(resultado.get(0).getChamadaFeita());
    }

    @Test
    void deveRetornarAulaCompletaPorId() {

        TemaAula tema = mock(TemaAula.class);

        aula.setTema(tema);

        when(repository.findById(1))
                .thenReturn(Optional.of(aula));

        when(chamadaAulaRepository.existsByAula(aula))
                .thenReturn(false);

        when(mapper.toResponse(aula))
                .thenReturn(responseDTO);

        when(temaMapper.toResponse(any()))
                .thenReturn(mock(TemaAulaResponseDTO.class));

        when(materiaMapper.toResponse(any()))
                .thenReturn(mock(MateriaResponseDTO.class));

        AulaComTemaEMateriaResponseDTO resultado =
                service.getAulaComTemaEMateriaPorId(1);

        assertNotNull(resultado);
        assertFalse(resultado.getChamadaFeita());
    }

    @Test
    void deveRetornarAulasPorTurma() {

        TemaAula tema = mock(TemaAula.class);
        Turma turma = mock(Turma.class);
        aula.setTema(tema);
        aula.setTurma(turma);

        when(repository.findByTurmaIdTurma(1))
                .thenReturn(List.of(aula));

        when(chamadaAulaRepository.existsByAula(aula))
                .thenReturn(true);

        when(turmaMapper.toResponse(any(Turma.class)))
                .thenReturn(turmaResponseDTO);

        when(mapper.toResponse(aula))
                .thenReturn(responseDTO);

        when(temaMapper.toResponse(any()))
                .thenReturn(mock(TemaAulaResponseDTO.class));

        when(materiaMapper.toResponse(any()))
                .thenReturn(mock(MateriaResponseDTO.class));

        when(pessoaMapper.toResumidoResponse(any()))
                .thenReturn(mock(PessoaResumidoResponseDTO.class));

        List<AulaComTemaEMateriaComInstrutorResponseDTO> resultado =
                service.getAulasPorTurma(1);

        assertEquals(1, resultado.size());
    }

    @Test
    void deveRemanejarAulaComSucesso() {

        Pessoa professor = new Pessoa();
        professor.setIdPessoa(10);

        Turma turma = new Turma();
        turma.setIdTurma(20);

        aula.setInstrutor(professor);
        aula.setTurma(turma);

        MovimentacaoAulaDTO mov =
                new MovimentacaoAulaDTO(
                        1,
                        "2025-06-20",
                        "08:00"
                );

        when(repository.findById(1))
                .thenReturn(Optional.of(aula));

        when(repository.findByInstrutorIdPessoaAndDataAulaAndIdAulaNot(
                anyInt(), any(), anyInt()))
                .thenReturn(List.of());

        when(repository.findByTurmaIdTurmaAndDataAulaAndIdAulaNot(
                anyInt(), any(), anyInt()))
                .thenReturn(List.of());

        service.remanejarAulasEmLote(List.of(mov));

        verify(repository).save(aula);

        assertNotNull(aula.getDataAula());
        assertNotNull(aula.getHoraInicio());
        assertNotNull(aula.getHoraFim());
    }

    @Test
    void deveLancarExcecaoQuandoProfessorPossuirConflito() {

        Pessoa professor = new Pessoa();
        professor.setIdPessoa(1);
        professor.setNome("João");

        aula.setInstrutor(professor);
        aula.setIdAula(1);

        Aula conflito = new Aula();
        conflito.setHoraInicio(Time.valueOf("08:00:00"));
        conflito.setHoraFim(Time.valueOf("10:00:00"));

        MovimentacaoAulaDTO mov =
                new MovimentacaoAulaDTO(
                        1,
                        "2025-06-20",
                        "09:00"
                );

        when(repository.findById(1))
                .thenReturn(Optional.of(aula));

        when(repository.findByInstrutorIdPessoaAndDataAulaAndIdAulaNot(
                anyInt(), any(), anyInt()))
                .thenReturn(List.of(conflito));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> service.remanejarAulasEmLote(List.of(mov))
        );

        assertTrue(ex.getMessage().contains("Conflito"));
    }

    @Test
    void importaAulaValidaERegistraConflitoComoPendencia() throws Exception {
        Turma turma = new Turma(); turma.setIdTurma(20);
        Pessoa professor = new Pessoa(); professor.setIdPessoa(10);
        TemaAula tema = new TemaAula(); tema.setIdTema(30);
        when(turmaRepository.findByNomeTurma("Turma A")).thenReturn(Optional.of(turma));
        when(pessoaRepository.findByNome("Ana")).thenReturn(Optional.of(professor));
        when(temaAulaRepository.findByTituloTema("Álgebra")).thenReturn(Optional.of(tema));
        when(repository.findByTurmaIdTurmaAndDataAula(eq(20), any())).thenReturn(List.of());
        when(repository.findByInstrutorIdPessoaAndDataAula(eq(10), any())).thenReturn(List.of());
        when(repository.save(any(Aula.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RelatorioImportacaoResponseDTO result = service.importarCronograma(planilha("07/12/2026"));

        assertEquals(1, result.totalProcessado());
        assertEquals(1, result.totalSucesso());
        assertEquals(0, result.totalFalhas());
        verify(repository, atLeastOnce()).save(argThat(saved -> saved.getStatusAula() == StatusAula.AGENDADA
                && saved.getHoraFim().toLocalTime().equals(java.time.LocalTime.of(9, 30))));

        Aula existing = new Aula(); existing.setHoraInicio(Time.valueOf("08:00:00"));
        existing.setHoraFim(Time.valueOf("09:30:00"));
        when(repository.findByTurmaIdTurmaAndDataAula(eq(20), any())).thenReturn(List.of(existing));
        service.importarCronograma(planilha("07/12/2026"));
        verify(repository, atLeastOnce()).save(argThat(saved -> saved.getDataAula() == null
                && saved.getHoraInicio() == null && saved.getHoraFim() == null));
    }

    @Test
    void paginaAulasEResumosDoDiaMantemResultadoDoRepositorio() {
        var pageable = PageRequest.of(0, 10);
        Page<Aula> page = new PageImpl<>(List.of(aula));
        when(repository.findAll(pageable)).thenReturn(page);
        when(mapper.toResponse(aula)).thenReturn(responseDTO);
        assertEquals(1, service.getAllAulas(pageable).getTotalElements());

        var tema = new TemaAula();
        var materia = new chronos.tech.domain.model.classes.Materia();
        tema.setIdMateria(materia);
        aula.setTema(tema);
        when(repository.findByDataAulaAndInstrutorIdPessoa(Date.valueOf("2026-12-07"), 3, pageable))
                .thenReturn(page);
        when(temaMapper.toResponse(tema)).thenReturn(mock(TemaAulaResponseDTO.class));
        when(materiaMapper.toResponse(materia)).thenReturn(mock(MateriaResponseDTO.class));
        when(chamadaAulaRepository.existsByAula(aula)).thenReturn(true);
        var result = service.getAulasDoDia(Date.valueOf("2026-12-07"), 3, pageable);
        assertEquals(1, result.getTotalElements());
        assertTrue(result.getContent().getFirst().getChamadaFeita());
    }

    @Test
    void bloqueiaSobreposicaoNaCriacaoEPermiteAulaAdjacenteNaAtualizacao() {
        var professor = new Pessoa(); professor.setIdPessoa(9);
        var turma = new Turma(); turma.setIdTurma(5);
        aula.setInstrutor(professor); aula.setTurma(turma);
        aula.setDataAula(Date.valueOf("2026-12-07"));
        aula.setHoraInicio(Time.valueOf("10:00:00")); aula.setHoraFim(Time.valueOf("11:00:00"));
        var dto = new AulaRequestDTO(Date.valueOf("2026-12-07"), Time.valueOf("10:30:00"),
                Time.valueOf("11:30:00"), "AGENDADA", null, 5L, 2L, 9L);
        when(mapper.toModel(dto)).thenReturn(aula);
        Aula conflito = new Aula(); conflito.setHoraInicio(Time.valueOf("10:15:00"));
        conflito.setHoraFim(Time.valueOf("10:45:00"));
        when(repository.findByInstrutorIdPessoaAndDataAula(9, Date.valueOf("2026-12-07")))
                .thenReturn(List.of(conflito));
        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.saveAula(dto));
        assertEquals(409, error.getStatusCode().value());
        verify(repository, never()).save(any());

        var adjacent = new Aula(); adjacent.setHoraInicio(Time.valueOf("09:00:00"));
        adjacent.setHoraFim(Time.valueOf("10:00:00"));
        when(repository.findById(1)).thenReturn(Optional.of(aula));
        when(repository.findByInstrutorIdPessoaAndDataAulaAndIdAulaNot(9, Date.valueOf("2026-12-07"), 1))
                .thenReturn(List.of(adjacent));
        when(repository.findByTurmaIdTurmaAndDataAulaAndIdAulaNot(5, Date.valueOf("2026-12-07"), 1))
                .thenReturn(List.of());
        when(repository.save(aula)).thenReturn(aula);
        when(mapper.toResponse(aula)).thenReturn(responseDTO);

        assertSame(responseDTO, service.updateAula(1, new AulaRequestDTO(Date.valueOf("2026-12-07"),
                Time.valueOf("10:00:00"), Time.valueOf("11:00:00"), "AGENDADA", null, 5L, 2L, 9L)));
        verify(repository).save(aula);
    }

    @Test
    void remanejamentoPreservaDuracaoExistenteELimpaDataQuandoSolicitado() {
        aula.setHoraInicio(Time.valueOf("08:00:00"));
        aula.setHoraFim(Time.valueOf("10:00:00"));
        when(repository.findById(1)).thenReturn(Optional.of(aula));
        when(repository.save(aula)).thenReturn(aula);

        service.remanejarAulasEmLote(List.of(new MovimentacaoAulaDTO(1, "2026-12-08", "9:30")));
        assertEquals(Time.valueOf("11:30:00"), aula.getHoraFim());
        service.remanejarAulasEmLote(List.of(new MovimentacaoAulaDTO(1, null, "09:00")));
        assertNull(aula.getDataAula());
        assertNull(aula.getHoraInicio());
        assertNull(aula.getHoraFim());
        verify(repository, times(2)).save(aula);
    }

    @Test
    void detalhesComTemaEListagensComTemaAusenteMantemRelacoesSeguras() {
        var pageable = PageRequest.of(0, 10);
        var tema = new TemaAula(); tema.setIdTema(3);
        var materia = new chronos.tech.domain.model.classes.Materia(); materia.setIdMateria(4);
        tema.setIdMateria(materia);
        aula.setTema(tema);
        var instructor = new Pessoa(); instructor.setIdPessoa(8); aula.setInstrutor(instructor);
        var turma = new Turma(); turma.setIdTurma(5); aula.setTurma(turma);
        when(repository.findAll()).thenReturn(List.of(aula));
        when(repository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(aula), pageable, 1));
        when(repository.findByTurmaIdTurma(5)).thenReturn(List.of(aula));
        when(repository.findByTurmaIdTurma(5, pageable)).thenReturn(new PageImpl<>(List.of(aula), pageable, 1));
        when(repository.findById(1)).thenReturn(Optional.of(aula));
        when(mapper.toResponse(aula)).thenReturn(responseDTO);
        when(temaMapper.toResponse(tema)).thenReturn(mock(TemaAulaResponseDTO.class));
        when(materiaMapper.toResponse(materia)).thenReturn(mock(MateriaResponseDTO.class));
        when(pessoaMapper.toResumidoResponse(instructor)).thenReturn(mock(PessoaResumidoResponseDTO.class));
        when(turmaMapper.toResponse(turma)).thenReturn(turmaResponseDTO);
        when(chamadaAulaRepository.existsByAula(aula)).thenReturn(false);

        assertEquals(1, service.getAllAulasDetails().size());
        assertEquals(1, service.getAllAulasDetails(pageable).getTotalElements());
        assertEquals(1, service.getAulasPorTurma(5).size());
        assertEquals(1, service.getAulasPorTurma(5, pageable).getTotalElements());
        assertSame(responseDTO, service.getAulaComTemaEMateriaPorId(1).getAula());

        aula.setTema(null);
        assertEquals(1, service.getAllAulasDetails().size());
        verify(materiaMapper).toResponse(null);
    }

    @Test
    void importacaoRecusaDataImpossivelSemSalvar() throws Exception {
        RelatorioImportacaoResponseDTO result = service.importarCronograma(planilha("31/02/2026"));
        assertEquals(1, result.totalFalhas());
        assertTrue(result.falhas().get(0).motivoErro().contains("Data ou horário inválido"));
        verify(repository, never()).save(any());
    }

    @Test
    void importacaoRelataReferenciasAusentesEIgnoraRegistroIdentico() throws Exception {
        when(turmaRepository.findByNomeTurma("Turma A")).thenReturn(Optional.empty());
        var missingClass = service.importarCronograma(planilha("07/12/2026"));
        assertEquals(1, missingClass.totalFalhas());
        assertTrue(missingClass.falhas().getFirst().motivoErro().contains("Turma não encontrada"));
        verify(repository, never()).save(any());

        Turma turma = new Turma(); turma.setIdTurma(20);
        when(turmaRepository.findByNomeTurma("Turma A")).thenReturn(Optional.of(turma));
        when(pessoaRepository.findByNome("Ana")).thenReturn(Optional.empty());
        var missingTeacher = service.importarCronograma(planilha("07/12/2026"));
        assertTrue(missingTeacher.falhas().getFirst().motivoErro().contains("Professor não encontrado"));

        Pessoa teacher = new Pessoa(); teacher.setIdPessoa(10);
        when(pessoaRepository.findByNome("Ana")).thenReturn(Optional.of(teacher));
        when(temaAulaRepository.findByTituloTema("Álgebra")).thenReturn(Optional.empty());
        var missingTopic = service.importarCronograma(planilha("07/12/2026"));
        assertTrue(missingTopic.falhas().getFirst().motivoErro().contains("Tema não encontrado"));

        TemaAula theme = new TemaAula(); theme.setIdTema(30);
        when(temaAulaRepository.findByTituloTema("Álgebra")).thenReturn(Optional.of(theme));
        Aula identical = new Aula(); identical.setHoraInicio(Time.valueOf("08:00:00"));
        identical.setHoraFim(Time.valueOf("09:30:00")); identical.setInstrutor(teacher); identical.setTema(theme);
        when(repository.findByTurmaIdTurmaAndDataAula(eq(20), any())).thenReturn(List.of(identical));
        when(repository.findByInstrutorIdPessoaAndDataAula(eq(10), any())).thenReturn(List.of(identical));
        var duplicate = service.importarCronograma(planilha("07/12/2026"));
        assertEquals(1, duplicate.totalSucesso());
        assertEquals(0, duplicate.totalFalhas());
        verify(repository, never()).save(any());
    }

    private MockMultipartFile planilha(String data) throws Exception {
        byte[] bytes;
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Cronograma");
            sheet.createRow(0).createCell(1).setCellValue("Cronograma");
            var header = sheet.createRow(1);
            for (int column = 1; column <= 6; column++) header.createCell(column).setCellValue("Coluna");
            var row = sheet.createRow(2);
            row.createCell(1).setCellValue(data);
            row.createCell(2).setCellValue("08:00");
            row.createCell(3).setCellValue("Turma A");
            row.createCell(4).setCellValue("Álgebra");
            row.createCell(5).setCellValue("Ana");
            row.createCell(6).setCellValue("-");
            workbook.write(out); bytes = out.toByteArray();
        }
        return new MockMultipartFile("file", "cronograma.xlsx", "application/octet-stream", bytes);
    }



}
