package chronos.tech.ServiceTest;

import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.model.enums.StatusTurma;
import chronos.tech.domain.model.classes.compostas.MatriculaTurmaId;
import chronos.tech.infrastructure.adapter.out.persistence.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PersistenceAdaptersTest {
    @Test
    void homeAdapterDelegatesQueriesAndConvertsLessonIds() {
        var turmas = mock(SpringDataTurmaRepository.class);
        var matriculas = mock(SpringDataMatriculaTurmaRepository.class);
        var pessoas = mock(SpringDataPessoaRepository.class);
        var aulas = mock(SpringDataAulaRepository.class);
        var eventos = mock(SpringDataEventoRepository.class);
        var chamadas = mock(SpringDataChamadaAulaRepository.class);
        var adapter = new HomeRepositoryAdapter(turmas, matriculas, pessoas, aulas, eventos, chamadas);
        var today = LocalDate.of(2026, 5, 20);
        var sqlToday = Date.valueOf(today);
        var turmaList = List.of(mock(Turma.class));
        var aulaList = List.of(mock(Aula.class));
        var eventoList = List.of(mock(Evento.class));
        var chamadaList = List.of(mock(ChamadaAula.class));
        when(turmas.findByStatusTurma(StatusTurma.EM_ANDAMENTO)).thenReturn(turmaList);
        when(matriculas.findActiveEnrollments(StatusTurma.EM_ANDAMENTO)).thenReturn(List.of(mock(MatriculaTurma.class)));
        when(pessoas.findActiveStudents()).thenReturn(List.of(mock(Pessoa.class)));
        when(aulas.findAll()).thenReturn(aulaList);
        when(aulas.findByInstrutorIdPessoa(7)).thenReturn(aulaList);
        when(eventos.findAll()).thenReturn(eventoList);
        when(chamadas.findByAulaIdAulaIn(List.of(2L, 3L))).thenReturn(chamadaList);
        when(aulas.findLessonsBetween(sqlToday, sqlToday)).thenReturn(aulaList);
        when(aulas.findAssignedLessonsBetween(7, sqlToday, sqlToday)).thenReturn(aulaList);
        when(aulas.findScheduledLessonsFrom(sqlToday)).thenReturn(aulaList);
        when(eventos.findUpcomingEvents(today, today)).thenReturn(eventoList);
        when(eventos.findCompletedEvents(today, today)).thenReturn(eventoList);
        when(turmas.countByStatus(StatusTurma.EM_ANDAMENTO)).thenReturn(4L);
        when(matriculas.countActiveEnrollments(StatusTurma.EM_ANDAMENTO)).thenReturn(5L);
        when(pessoas.countActiveStudents()).thenReturn(6L);
        when(aulas.countLessonsBetween(sqlToday, sqlToday)).thenReturn(7L);

        assertEquals(turmaList, adapter.findActiveClasses());
        assertEquals(1, adapter.findActiveEnrollments().size());
        assertEquals(1, adapter.findActiveStudents().size());
        assertEquals(aulaList, adapter.findAllLessons());
        assertEquals(aulaList, adapter.findAssignedLessons(7));
        assertEquals(eventoList, adapter.findAllEvents());
        assertEquals(chamadaList, adapter.findCallsForLessons(List.of(2, 3)));
        assertTrue(adapter.findCallsForLessons(List.of()).isEmpty());
        verify(chamadas, never()).findByAulaIdAulaIn(List.of());
        assertEquals(aulaList, adapter.findLessonsBetween(today, today));
        assertEquals(aulaList, adapter.findAssignedLessonsBetween(7, today, today));
        assertEquals(aulaList, adapter.findScheduledLessonsFrom(today));
        assertEquals(eventoList, adapter.findUpcomingEvents(today, today));
        assertEquals(eventoList, adapter.findCompletedEvents(today, today));
        assertEquals(4L, adapter.countActiveClasses());
        assertEquals(5L, adapter.countActiveEnrollments());
        assertEquals(6L, adapter.countActiveStudents());
        assertEquals(7L, adapter.countLessonsBetween(today, today));
    }

    @Test
    void pessoaAdapterPreservesRepositoryResultsAcrossLookupsAndCounts() {
        var repository = mock(SpringDataPessoaRepository.class);
        var adapter = new PessoaRepositoryAdapter(repository);
        var person = mock(Pessoa.class);
        var page = new PageImpl<>(List.of(person));
        var pageable = PageRequest.of(0, 10);
        when(repository.save(person)).thenReturn(person);
        when(repository.findById(9L)).thenReturn(Optional.of(person));
        when(repository.findByTipoVinculo("Aluno", pageable)).thenReturn(page);
        when(repository.findByTipoVinculoId(3, pageable)).thenReturn(page);
        when(repository.findInstrutoresAtivos()).thenReturn(List.of(person));
        when(repository.countTotal()).thenReturn(10L);
        when(repository.countByTipoVinculo("Aluno")).thenReturn(8L);
        when(repository.countByTipoVinculoId(3)).thenReturn(8L);
        when(repository.countMembrosAtivos()).thenReturn(6L);
        when(repository.countMembros()).thenReturn(7L);
        when(repository.findByNome("Ana")).thenReturn(Optional.of(person));
        when(repository.findByEmailIgnoreCase("ana@exemplo.com")).thenReturn(Optional.of(person));
        when(repository.findActiveStudents()).thenReturn(List.of(person));

        assertSame(person, adapter.save(person));
        assertSame(person, adapter.findById(9L).orElseThrow());
        assertEquals(page, adapter.findByTipoVinculo("Aluno", pageable));
        assertEquals(page, adapter.findByTipoVinculoId(3, pageable));
        assertEquals(List.of(person), adapter.findInstrutoresAtivos());
        assertEquals(10L, adapter.countTotal());
        assertEquals(8L, adapter.countByTipoVinculo("Aluno"));
        assertEquals(8L, adapter.countByTipoVinculoId(3));
        assertEquals(6L, adapter.countMembrosAtivos());
        assertEquals(7L, adapter.countMembros());
        assertNotNull(adapter.countByGenero());
        assertNotNull(adapter.findAllDatasNascimento());
        assertNotNull(adapter.findDatasNascimentoEGenero());
        assertSame(person, adapter.findByNome("Ana").orElseThrow());
        assertSame(person, adapter.findByEmail("ana@exemplo.com").orElseThrow());
        assertNotNull(adapter.findPublicoExternoAtivoSemMatricula());
        assertEquals(List.of(person), adapter.findActiveStudents());
        verify(repository).findByEmailIgnoreCase("ana@exemplo.com");
    }

    @Test
    void aulaAdapterDelegatesListPageLookupSaveAndDeleteOperations() {
        var repository = mock(SpringDataAulaRepository.class);
        var adapter = new AulaRepositoryAdapter(repository);
        var aula = mock(Aula.class);
        var pessoa = mock(Pessoa.class);
        var list = List.of(aula);
        var date = Date.valueOf(LocalDate.of(2026, 5, 20));
        var pageable = PageRequest.of(0, 10);
        Page<Aula> page = new PageImpl<>(list);
        when(repository.findAll()).thenReturn(list);
        when(repository.findAll(pageable)).thenReturn(page);
        when(repository.findById(1)).thenReturn(Optional.of(aula));
        when(repository.save(aula)).thenReturn(aula);
        when(repository.findInstrutoresAtivos()).thenReturn(List.of(pessoa));
        when(repository.findByDataAulaAndInstrutorIdPessoa(date, 2)).thenReturn(list);
        when(repository.findByDataAulaAndInstrutorIdPessoa(date, 2, pageable)).thenReturn(page);
        when(repository.findByInstrutorIdPessoaAndDataAula(2, date)).thenReturn(list);
        when(repository.findByTurmaIdTurma(4)).thenReturn(list);
        when(repository.findByTurmaIdTurma(4, pageable)).thenReturn(page);
        when(repository.findByTurmaIdTurmaAndDataAula(4, date)).thenReturn(list);
        when(repository.findByInstrutorIdPessoaAndDataAulaAndIdAulaNot(2, date, 9)).thenReturn(list);
        when(repository.findByTurmaIdTurmaAndDataAulaAndIdAulaNot(4, date, 9)).thenReturn(list);

        assertEquals(list, adapter.findAll());
        assertEquals(page, adapter.findAll(pageable));
        assertSame(aula, adapter.findById(1).orElseThrow());
        assertSame(aula, adapter.save(aula));
        adapter.deleteById(1);
        assertEquals(List.of(pessoa), adapter.findInstrutoresAtivos());
        assertEquals(list, adapter.findByDataAulaAndInstrutorIdPessoa(date, 2));
        assertEquals(page, adapter.findByDataAulaAndInstrutorIdPessoa(date, 2, pageable));
        assertEquals(list, adapter.findByInstrutorIdPessoaAndDataAula(2, date));
        assertEquals(list, adapter.findByTurmaIdTurma(4));
        assertEquals(page, adapter.findByTurmaIdTurma(4, pageable));
        assertEquals(list, adapter.findByTurmaIdTurmaAndDataAula(4, date));
        assertEquals(list, adapter.findByInstrutorIdPessoaAndDataAulaAndIdAulaNot(2, date, 9));
        assertEquals(list, adapter.findByTurmaIdTurmaAndDataAulaAndIdAulaNot(4, date, 9));
        verify(repository).deleteById(1);
    }

    @Test
    void engagementAdapterMapsAggregateRowsAndHandlesNullCountsAndIds() {
        var repository = mock(SpringDataEngajamentoAtividadesRepository.class);
        var adapter = new EngajamentoAtividadesRepositoryAdapter(repository);
        var today = LocalDate.of(2026, 5, 20);
        when(repository.findResumoEventosRealizadosAte(today)).thenReturn(List.of(
                new Object[]{12L, "Roda", today, "Centro", "Cultura", "Oficina", 8, 5L},
                new Object[]{null, "Sem contagem", today, "Bairro", "Cultura", "Oficina", null, null}));
        when(repository.findParticipantesPresentesAte(today)).thenReturn(List.of(new Object[]{10L, 3L, today}, new Object[]{null, null, today}));
        when(repository.findPrimeiraMatriculaPorPessoa()).thenReturn(List.of(new Object[]{10L, today}, new Object[]{null, today}));

        var events = adapter.findResumoEventosRealizadosAte(today);
        assertEquals(12, events.getFirst().idEvento());
        assertEquals(8L, events.getFirst().inscritos());
        assertEquals(5L, events.getFirst().presentes());
        assertEquals(0L, events.get(1).inscritos());
        assertEquals(0L, events.get(1).presentes());
        var attendees = adapter.findParticipantesPresentesAte(today);
        assertEquals(10, attendees.getFirst().idPessoa());
        assertEquals(3, attendees.getFirst().idTipoVinculo());
        assertNull(attendees.get(1).idPessoa());
        var firstEnrollments = adapter.findPrimeiraMatriculaPorPessoa();
        assertEquals(today, firstEnrollments.get(10));
        assertTrue(firstEnrollments.containsKey(null));
    }

    @Test
    void matriculaAdapterNormalizesSearchAndSkipsEmptyRecipientQuery() {
        var repository = mock(SpringDataMatriculaTurmaRepository.class);
        var adapter = new MatriculaTurmaRepositoryAdapter(repository);
        var id = new MatriculaTurmaId(2, 7);
        var enrollment = mock(MatriculaTurma.class);
        var person = mock(Pessoa.class);
        var recipient = mock(EventoDestinatario.class);
        var pageable = PageRequest.of(0, 10);
        Page<MatriculaTurma> page = new PageImpl<>(List.of(enrollment));
        Page<Pessoa> peoplePage = new PageImpl<>(List.of(person));
        var date = LocalDate.of(2026, 5, 20);
        when(repository.findAll()).thenReturn(List.of(enrollment));
        when(repository.findById(id)).thenReturn(Optional.of(enrollment));
        when(repository.save(enrollment)).thenReturn(enrollment);
        when(repository.findByTurmaIdTurma(2)).thenReturn(List.of(enrollment));
        when(repository.findByPessoaIdPessoa(7)).thenReturn(List.of(enrollment));
        when(repository.findByTurmaIdTurma(2, pageable)).thenReturn(page);
        when(repository.findAlunos("ana", pageable)).thenReturn(peoplePage);
        when(repository.findAlunos("", pageable)).thenReturn(peoplePage);
        when(repository.findAlunosDisponiveis(2, pageable)).thenReturn(peoplePage);
        when(repository.findDestinatariosAtivosEmTurmasIniciadas(List.of(2), StatusTurma.EM_ANDAMENTO, date))
                .thenReturn(List.of(recipient));

        assertEquals(List.of(enrollment), adapter.findAll());
        assertEquals(Optional.of(enrollment), adapter.findById(id));
        assertSame(enrollment, adapter.save(enrollment));
        adapter.deleteById(id);
        assertEquals(List.of(enrollment), adapter.findByTurmaIdTurma(2));
        assertEquals(List.of(enrollment), adapter.findByPessoaIdPessoa(7));
        assertEquals(page, adapter.findByTurmaIdTurma(2, pageable));
        assertEquals(peoplePage, adapter.findAlunos(" ana ", pageable));
        assertEquals(peoplePage, adapter.findAlunos(null, pageable));
        assertEquals(peoplePage, adapter.findAlunosDisponiveis(2, pageable));
        assertTrue(adapter.findDestinatariosAtivosEmTurmasIniciadas(null, date).isEmpty());
        assertTrue(adapter.findDestinatariosAtivosEmTurmasIniciadas(List.of(), date).isEmpty());
        assertEquals(List.of(recipient), adapter.findDestinatariosAtivosEmTurmasIniciadas(List.of(2), date));
        verify(repository, never()).findDestinatariosAtivosEmTurmasIniciadas(List.of(), StatusTurma.EM_ANDAMENTO, date);
        verify(repository).deleteById(id);
    }

    @Test
    void chamadaAdapterDelegatesCrudAndHandlesEmptyStudentFilter() {
        var repository = mock(SpringDataChamadaAulaRepository.class);
        var adapter = new ChamadaAulaRepositoryAdapter(repository);
        var call = mock(ChamadaAula.class);
        var lesson = mock(Aula.class);
        var list = List.of(call);
        when(repository.findAll()).thenReturn(list);
        when(repository.findById(12L)).thenReturn(Optional.of(call));
        when(repository.save(call)).thenReturn(call);
        when(repository.findByPessoaIdPessoaAndAulaTurmaIdTurma(4, 5)).thenReturn(list);
        when(repository.findByPessoaIdPessoaInAndAulaTurmaIdTurma(List.of(4), 5)).thenReturn(list);
        when(repository.findByAulaTurmaIdTurma(5)).thenReturn(list);
        when(repository.saveAll(list)).thenReturn(list);
        when(repository.existsByAula(lesson)).thenReturn(true);
        when(repository.findByAulaIdAula(9L)).thenReturn(list);

        assertEquals(list, adapter.findAll());
        assertEquals(Optional.of(call), adapter.findById(12L));
        assertSame(call, adapter.save(call));
        adapter.deleteById(12L);
        assertEquals(list, adapter.findByPessoaIdPessoaAndAulaTurmaIdTurma(4, 5));
        assertTrue(adapter.findByPessoaIdPessoaInAndAulaTurmaIdTurma(List.of(), 5).isEmpty());
        assertEquals(list, adapter.findByPessoaIdPessoaInAndAulaTurmaIdTurma(List.of(4), 5));
        assertEquals(list, adapter.findByAulaTurmaIdTurma(5));
        assertEquals(list, adapter.saveAll(list));
        assertTrue(adapter.existsByAula(lesson));
        assertEquals(list, adapter.findByAulaIdAula(9L));
        verify(repository, never()).findByPessoaIdPessoaInAndAulaTurmaIdTurma(List.of(), 5);
        verify(repository).deleteById(12L);
    }
}
