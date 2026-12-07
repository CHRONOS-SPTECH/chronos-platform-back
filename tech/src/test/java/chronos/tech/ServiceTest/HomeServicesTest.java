package chronos.tech.ServiceTest;

import chronos.tech.application.service.home.*;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.Usuario;
import chronos.tech.domain.port.HomeRepository;
import chronos.tech.infrastructure.security.CustomUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HomeServicesTest {
    @Mock private HomeRepository repository;
    private HomeCalculationSupport calculations;

    @BeforeEach
    void setup() { calculations = new HomeCalculationSupport(repository); }

    @Test
    void diretorRecebeIndicadoresEListasVazias() {
        when(repository.findActiveClasses()).thenReturn(List.of());
        when(repository.findActiveEnrollments()).thenReturn(List.of());
        when(repository.findLessonsBetween(any(), any())).thenReturn(List.of());
        when(repository.findUpcomingEvents(any(), any())).thenReturn(List.of());
        when(repository.findCompletedEvents(any(), any())).thenReturn(List.of());
        when(repository.findCallsForLessons(anyList())).thenReturn(List.of());
        when(repository.countActiveClasses()).thenReturn(2L);

        var result = new DirectorHomeService(repository, calculations).build();

        assertEquals("diretor", result.meta().profile());
        assertEquals(2L, result.indicators().activeClasses());
        assertEquals(3, result.schoolFollowUp().size());
        assertEquals(5, result.eventsCompletedByMonth().series().size());
    }

    @Test
    void secretariaCalculaAlunosSemTurmaEContadores() {
        when(repository.findActiveEnrollments()).thenReturn(List.of());
        when(repository.findScheduledLessonsFrom(any())).thenReturn(List.of());
        when(repository.findAllLessons()).thenReturn(List.of());
        when(repository.findUpcomingEvents(any(), any())).thenReturn(List.of());
        when(repository.findActiveStudents()).thenReturn(List.of());
        when(repository.countLessonsBetween(any(), any())).thenReturn(4L);
        when(repository.countActiveEnrollments()).thenReturn(3L);
        when(repository.countActiveClasses()).thenReturn(2L);

        var result = new SecretaryHomeService(repository, calculations).build();

        assertEquals("secretaria", result.meta().profile());
        assertEquals(3L, result.indicators().activeEnrollments());
        assertEquals(4L, result.indicators().lessonsScheduledThisWeek());
        assertEquals(3, result.operationalQueue().size());
    }

    @Test
    void instrutorSemVinculoRecebeAcessoNegado() {
        var service = new InstructorHomeService(repository, calculations);
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> service.build(null));

        Usuario user = new Usuario();
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.build(new CustomUserPrincipal(user, List.of())));
    }

    @Test
    void instrutorRecebeSemanaSemAulas() {
        Pessoa pessoa = new Pessoa(); pessoa.setIdPessoa(17);
        Usuario user = new Usuario(); user.setPessoa(pessoa);
        when(repository.findAssignedLessonsBetween(anyInt(), any(), any())).thenReturn(List.of());
        when(repository.findActiveClasses()).thenReturn(List.of());
        when(repository.findActiveEnrollments()).thenReturn(List.of());

        var result = new InstructorHomeService(repository, calculations)
                .build(new CustomUserPrincipal(user, List.of()));

        assertEquals(17, result.meta().instructorId());
        assertEquals(7, result.weeklyTeachingHours().series().size());
        assertTrue(result.todaySchedule().isEmpty());
        assertEquals(0L, result.indicators().lessonsToday());
    }
}
