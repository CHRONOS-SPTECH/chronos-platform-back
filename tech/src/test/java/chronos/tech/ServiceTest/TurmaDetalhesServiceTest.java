package chronos.tech.ServiceTest;

import chronos.tech.application.service.TurmaDetalhesService;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.model.enums.StatusAula;
import chronos.tech.domain.model.enums.StatusTurma;
import chronos.tech.domain.port.AulaRepository;
import chronos.tech.domain.port.ChamadaAulaRepository;
import chronos.tech.domain.port.MatriculaTurmaRepository;
import chronos.tech.domain.port.TurmaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TurmaDetalhesServiceTest {
    @Mock private TurmaRepository turmas;
    @Mock private AulaRepository aulas;
    @Mock private MatriculaTurmaRepository matriculas;
    @Mock private ChamadaAulaRepository chamadas;
    @InjectMocks private TurmaDetalhesService service;

    @Test
    void detalhaIndicadoresPresencaEProximaAula() {
        Turma turma = new Turma(); turma.setIdTurma(4); turma.setNomeTurma("Turma A");
        turma.setDataInicio(LocalDate.now().minusDays(10)); turma.setDataEncerramento(LocalDate.now().plusDays(10));
        turma.setStatusTurma(StatusTurma.EM_ANDAMENTO);
        Pessoa aluno = new Pessoa(); aluno.setIdPessoa(2);
        TipoVinculo vinculo = new TipoVinculo(); vinculo.setIdTipoVinculo(2); aluno.setTipoVinculo(vinculo);
        MatriculaTurma matricula = new MatriculaTurma(); matricula.setPessoa(aluno); matricula.setTurma(turma);
        Aula upcoming = new Aula(); upcoming.setIdAula(8); upcoming.setStatusAula(StatusAula.AGENDADA);
        upcoming.setDataAula(java.sql.Date.valueOf(LocalDate.now().plusDays(1)));
        upcoming.setHoraInicio(Time.valueOf(LocalTime.of(10, 0)));
        upcoming.setHoraFim(Time.valueOf(LocalTime.of(11, 0)));
        TemaAula tema = new TemaAula(); tema.setTituloTema("Álgebra"); upcoming.setTema(tema);
        Pessoa instrutor = new Pessoa(); instrutor.setIdPessoa(9); instrutor.setNome("Instrutor"); instrutor.setEmail("i@x"); upcoming.setInstrutor(instrutor);
        Aula realizada = new Aula(); realizada.setIdAula(7); realizada.setStatusAula(StatusAula.REALIZADA);
        ChamadaAula chamada = new ChamadaAula(); chamada.setAula(realizada); chamada.setPessoa(aluno); chamada.setCompareceu(true);

        when(turmas.findById(4L)).thenReturn(Optional.of(turma));
        when(matriculas.findByTurmaIdTurma(4)).thenReturn(List.of(matricula));
        when(aulas.findByTurmaIdTurma(4)).thenReturn(List.of(upcoming, realizada));
        when(chamadas.findByAulaTurmaIdTurma(4)).thenReturn(List.of(chamada));

        var result = service.obter(4L);

        assertEquals(1L, result.indicadores().total_alunos());
        assertEquals(100.0, result.indicadores().percentual_presenca_media());
        assertEquals(2L, result.indicadores().aulas_planejadas());
        assertEquals("Álgebra", result.proxima_aula().tema());
        assertEquals("Instrutor", result.responsavel().nome());
    }

    @Test
    void retornaSemProximaAulaEComPresencaNulaQuandoNaoHaChamadas() {
        Turma turma = new Turma(); turma.setIdTurma(5); turma.setNomeTurma("Turma B");
        when(turmas.findById(5L)).thenReturn(Optional.of(turma));
        when(matriculas.findByTurmaIdTurma(5)).thenReturn(List.of());
        when(aulas.findByTurmaIdTurma(5)).thenReturn(List.of());
        when(chamadas.findByAulaTurmaIdTurma(5)).thenReturn(List.of());

        var result = service.obter(5L);

        assertNull(result.proxima_aula());
        assertNull(result.responsavel());
        assertNull(result.indicadores().percentual_presenca_media());
    }

    @Test
    void turmaInexistenteRetorna404() {
        when(turmas.findById(90L)).thenReturn(Optional.empty());
        assertEquals(404, org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.web.server.ResponseStatusException.class, () -> service.obter(90L))
                .getStatusCode().value());
    }
}
