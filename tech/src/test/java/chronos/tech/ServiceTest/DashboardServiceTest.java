package chronos.tech.ServiceTest;

import chronos.tech.application.dto.dashboard.DashboardFaixaEtariaResponseDTO;
import chronos.tech.application.dto.dashboard.DashboardGeneroResponseDTO;
import chronos.tech.application.dto.dashboard.DashboardInstrutoresResponseDTO;
import chronos.tech.application.dto.dashboard.DashboardNivelResponseDTO;
import chronos.tech.application.dto.dashboard.DashboardResumoResponseDTO;
import chronos.tech.application.service.DashboardService;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.enums.StatusTurma;
import chronos.tech.domain.port.AulaRepository;
import chronos.tech.domain.port.HistoricoAcademicoRepository;
import chronos.tech.domain.port.PessoaRepository;
import chronos.tech.domain.port.TurmaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {
    @Mock private PessoaRepository pessoaRepository;
    @Mock private TurmaRepository turmaRepository;
    @Mock private HistoricoAcademicoRepository historicoRepository;
    @Mock private AulaRepository aulaRepository;
    @InjectMocks private DashboardService service;

    @Test
    void resumoCalculaTotaisPercentuaisEStatusDasTurmas() {
        when(pessoaRepository.countByTipoVinculoId(1)).thenReturn(2L);
        when(pessoaRepository.countByTipoVinculoId(2)).thenReturn(3L);
        when(pessoaRepository.countByTipoVinculoId(3)).thenReturn(4L);
        when(pessoaRepository.countByTipoVinculoId(4)).thenReturn(1L);
        when(pessoaRepository.countMembrosAtivos()).thenReturn(6L);
        when(pessoaRepository.countMembros()).thenReturn(8L);
        when(turmaRepository.countByStatus(StatusTurma.EM_ANDAMENTO)).thenReturn(5L);
        when(turmaRepository.countByStatus(StatusTurma.NAO_INICIADA)).thenReturn(2L);

        DashboardResumoResponseDTO result = service.getResumo();

        assertEquals(10L, result.comunidade_academica().total_pessoas());
        assertEquals(5L, result.comunidade_academica().membros());
        assertEquals(75L, result.engajamento_voluntario().percentual_quadro());
        assertEquals(5L, result.resumo_turmas().em_andamento());
        assertEquals(2L, result.resumo_turmas().nao_iniciadas());
    }

    @Test
    void resumoSemMembrosEvitaDivisaoPorZero() {
        when(pessoaRepository.countByTipoVinculoId(1)).thenReturn(0L);
        when(pessoaRepository.countByTipoVinculoId(2)).thenReturn(0L);
        when(pessoaRepository.countByTipoVinculoId(3)).thenReturn(0L);
        when(pessoaRepository.countByTipoVinculoId(4)).thenReturn(0L);
        when(pessoaRepository.countMembrosAtivos()).thenReturn(0L);
        when(pessoaRepository.countMembros()).thenReturn(0L);
        when(turmaRepository.countByStatus(StatusTurma.EM_ANDAMENTO)).thenReturn(0L);
        when(turmaRepository.countByStatus(StatusTurma.NAO_INICIADA)).thenReturn(0L);

        assertEquals(0L, service.getResumo().engajamento_voluntario().percentual_quadro());
    }

    @Test
    void instrutoresExpoemInicialEFonteDeAtividade() {
        Pessoa ativa = pessoa(1, "ana", null);
        Pessoa inativa = pessoa(2, "  ", LocalDate.now());
        when(aulaRepository.findInstrutoresAtivos()).thenReturn(List.of(ativa, inativa));

        DashboardInstrutoresResponseDTO result = service.getInstrutores();

        assertEquals(2, result.total_instrutores());
        assertEquals("A", result.instrutores().get(0).inicial());
        assertTrue(result.instrutores().get(0).ativo());
        assertEquals("", result.instrutores().get(1).inicial());
        assertFalse(result.instrutores().get(1).ativo());
    }

    @Test
    void niveisSemDadosSaoRetornadosComZero() {
        when(historicoRepository.countAlunosPorNivel()).thenReturn(List.of(
                new Object[]{1, 7L}, new Object[]{3, 2L}));

        List<DashboardNivelResponseDTO> result = service.getAlunosPorNivel();

        assertEquals(5, result.size());
        assertEquals(7L, result.get(0).total_alunos());
        assertEquals(0L, result.get(1).total_alunos());
        assertEquals(2L, result.get(2).total_alunos());
        assertEquals(0L, result.get(4).total_alunos());
    }

    @Test
    void distribuicaoDeGeneroArredondaPercentuaisParaCem() {
        when(pessoaRepository.countByGenero()).thenReturn(List.of(
                new Object[]{"Feminino", 1L}, new Object[]{"Masculino", 1L}, new Object[]{"Outro", 1L}));

        DashboardGeneroResponseDTO result = service.getGenero();

        assertEquals(100L, result.distribuicao_genero().stream()
                .mapToLong(DashboardGeneroResponseDTO.GeneroDTO::percentual).sum());
        assertEquals("Feminino", result.equilibrio_genero().predominancia());
        assertEquals("A base apresenta predominância Feminino de 34%", result.equilibrio_genero().nota());
    }

    @Test
    void distribuicaoDeGeneroVaziaRetornaEquilibrioVazio() {
        when(pessoaRepository.countByGenero()).thenReturn(List.of());

        DashboardGeneroResponseDTO result = service.getGenero();

        assertTrue(result.distribuicao_genero().isEmpty());
        assertEquals("", result.equilibrio_genero().predominancia());
        assertEquals(0L, result.equilibrio_genero().percentual_predominante());
    }

    @Test
    void faixaEtariaAgrupaIdadesGeneroEMedia() {
        LocalDate hoje = LocalDate.now();
        when(pessoaRepository.findDatasNascimentoEGenero()).thenReturn(List.of(
                new Object[]{hoje.minusYears(20), "Feminino"},
                new Object[]{hoje.minusYears(22), "Feminino"},
                new Object[]{hoje.minusYears(30), "Masculino"},
                new Object[]{hoje.minusYears(70), "Feminino"},
                new Object[]{hoje.minusYears(15), "Masculino"}));

        DashboardFaixaEtariaResponseDTO result = service.getFaixaEtaria();

        var faixa18a24 = result.faixas().get(0);
        var faixa25a34 = result.faixas().get(1);
        assertEquals("18-24", faixa18a24.faixa());
        assertEquals(2L, faixa18a24.mulheres());
        assertEquals(1L, faixa25a34.homens());
        assertEquals("18-24", result.resumo().idade_mais_comum());
        assertEquals(31, result.resumo().media_anos());
        assertEquals(1L, result.resumo().total_acima_65());
    }

    private Pessoa pessoa(Integer id, String nome, LocalDate dataSaida) {
        Pessoa pessoa = new Pessoa();
        pessoa.setIdPessoa(id);
        pessoa.setNome(nome);
        pessoa.setDataSaida(dataSaida);
        pessoa.setUrlFotoPerfil("foto-" + id);
        return pessoa;
    }
}
