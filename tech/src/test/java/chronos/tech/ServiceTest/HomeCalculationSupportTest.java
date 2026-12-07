package chronos.tech.ServiceTest;

import chronos.tech.application.service.home.HomeCalculationSupport;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.model.enums.StatusAula;
import chronos.tech.domain.port.HomeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HomeCalculationSupportTest {
    @Mock private HomeRepository repository;
    @InjectMocks private HomeCalculationSupport support;

    @Test
    void calculaSemanaTipoDeAlunoHorarioEDuracao() {
        assertEquals(LocalDate.of(2026, 12, 7), support.weekStart(LocalDate.of(2026, 12, 9)));
        Pessoa aluno = new Pessoa();
        TipoVinculo vinculo = new TipoVinculo();
        vinculo.setNome_vinculo("Membro força viva");
        aluno.setTipoVinculo(vinculo);
        assertTrue(support.isActiveStudent(aluno));
        aluno.setDataSaida(LocalDate.now());
        assertFalse(support.isActiveStudent(aluno));
        assertFalse(support.isActiveStudent(null));

        Aula aula = aula(1, LocalDate.of(2026, 12, 7), "10:00", "11:30", StatusAula.AGENDADA);
        assertEquals(1.5, support.durationHours(aula));
        assertEquals(0.0, support.durationHours(aula(2, LocalDate.now(), "12:00", "11:00", StatusAula.AGENDADA)));
        assertEquals(LocalDate.of(2026, 12, 7), support.dateOf(aula));
        assertEquals(OffsetDateTime.parse("2026-12-07T10:00-03:00"), support.startAt(aula));
        assertNull(support.startAt(new Aula()));
        assertEquals(List.of(1), support.lessonIds(List.of(aula)));
    }

    @Test
    void classificaAulaEFormataAssunto() {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-07T10:30-03:00");
        Aula encerrada = aula(1, now.toLocalDate().minusDays(1), "10:00", "11:00", StatusAula.AGENDADA);
        Aula emAndamento = aula(2, now.toLocalDate(), "10:00", "11:00", StatusAula.AGENDADA);
        Aula futura = aula(3, now.toLocalDate(), "11:00", "12:00", StatusAula.AGENDADA);
        Aula realizada = aula(4, now.toLocalDate(), "10:00", "11:00", StatusAula.REALIZADA);

        assertTrue(support.isPending(encerrada, now));
        assertEquals("attendancePending", support.attendanceState(encerrada, now));
        assertTrue(support.isInProgress(emAndamento, now));
        assertEquals("inProgress", support.attendanceState(emAndamento, now));
        assertTrue(support.isFuture(futura, now));
        assertEquals("notStarted", support.attendanceState(futura, now));
        assertEquals("realized", support.attendanceState(realizada, now));
        TemaAula tema = new TemaAula();
        tema.setTituloTema("Geometria");
        emAndamento.setTema(tema);
        assertEquals("Geometria", support.subject(emAndamento));
        assertNull(support.subject(new Aula()));
    }

    @Test
    void agregaEventosEConsultasNoIntervalo() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        Evento recent = new Evento();
        recent.setIdEvento(8);
        recent.setTitulo("Encontro");
        recent.setDataEvento(today);
        recent.setHoraInicioEvento(LocalTime.of(14, 0));
        recent.setLocalEvento("Auditório");
        CategoriaAtividade categoria = new CategoriaAtividade();
        categoria.setNome("Cultura");
        recent.setIdCategoria(categoria);
        Evento older = new Evento();
        older.setDataEvento(today.minusMonths(5));

        var series = support.eventSeries(List.of(recent, recent, older), today);
        assertEquals(2L, series.total());
        assertEquals(5, series.series().size());
        var item = support.eventItem(recent);
        assertEquals("Encontro", item.title());
        assertEquals("Cultura", item.category());
        assertEquals(OffsetDateTime.parse("2026-12-07T14:00-03:00"), item.startsAt());

        OffsetDateTime now = OffsetDateTime.parse("2026-12-07T23:00-03:00");
        when(repository.findUpcomingEvents(today, today.plusDays(30))).thenReturn(List.of(recent));
        when(repository.findCompletedEvents(today.minusMonths(4).withDayOfMonth(1), today)).thenReturn(List.of(recent));
        assertEquals(List.of(recent), support.upcomingEvents(now));
        assertEquals(List.of(recent), support.completedEvents(today));
        assertEquals(3L, support.item("x", 3, List.of(1, 2)).count());
    }

    @Test
    void detectaConflitosDeTurmaInstrutorEAusenciasRecorrentes() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        Pessoa instructor = new Pessoa(); instructor.setIdPessoa(5);
        Turma classA = new Turma(); classA.setIdTurma(10);
        Turma classB = new Turma(); classB.setIdTurma(11);
        Aula first = aula(1, today, "10:00", "11:00", StatusAula.AGENDADA);
        Aula second = aula(2, today, "10:30", "11:30", StatusAula.AGENDADA);
        first.setInstrutor(instructor); second.setInstrutor(instructor);
        first.setTurma(classA); second.setTurma(classB);
        assertEquals(List.of(10, 11), support.conflictingClassIds(List.of(first, second),
                OffsetDateTime.parse("2026-12-07T09:00-03:00")));

        Pessoa student = new Pessoa(); student.setIdPessoa(20);
        List<Aula> realized = List.of(1, 2, 3).stream().map(i -> aula(i,
                today.minusDays(3 - i), "08:00", "09:00", StatusAula.REALIZADA)).toList();
        List<ChamadaAula> calls = realized.stream().map(lesson -> {
            ChamadaAula call = new ChamadaAula(); call.setAula(lesson); call.setPessoa(student); call.setCompareceu(false); return call;
        }).toList();
        when(repository.findCallsForLessons(anyList())).thenReturn(calls);
        assertEquals(1L, support.recurringAbsences(realized, today));
    }

    private Aula aula(Integer id, LocalDate date, String start, String end, StatusAula status) {
        Aula aula = new Aula();
        aula.setIdAula(id); aula.setDataAula(java.sql.Date.valueOf(date));
        aula.setHoraInicio(Time.valueOf(LocalTime.parse(start)));
        aula.setHoraFim(Time.valueOf(LocalTime.parse(end)));
        aula.setStatusAula(status);
        return aula;
    }
}
