package chronos.tech.ServiceTest;

import chronos.tech.application.service.DashboardEngajamentoService;
import chronos.tech.domain.port.EngajamentoAtividadesRepository;
import chronos.tech.domain.port.EngajamentoAtividadesRepository.EventoParticipacaoResumo;
import chronos.tech.domain.port.EngajamentoAtividadesRepository.PessoaParticipanteResumo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardEngajamentoServiceTest {
    @Mock private EngajamentoAtividadesRepository repository;
    @InjectMocks private DashboardEngajamentoService service;

    @Test
    void calculaImpactoConversaoDestaquesCategoriasELocais() {
        LocalDate hoje = LocalDate.now();
        when(repository.findResumoEventosRealizadosAte(any())).thenReturn(List.of(
                evento(1, "Palestra", hoje, "Auditório", "Secretaria A", "Cultura", 10, 8),
                evento(2, "Oficina", hoje.minusDays(1), "Auditório", "Secretaria A", "Cultura", 10, 6),
                evento(3, "Feira", hoje.minusDays(2), " Praça ", "Secretaria B", "Educação", 10, 9),
                evento(4, "Sem inscritos", hoje.minusDays(3), " ", "Secretaria C", "Livre", 0, 0)));
        when(repository.findParticipantesPresentesAte(any())).thenReturn(List.of(
                new PessoaParticipanteResumo(1, 1, hoje.minusDays(10)),
                new PessoaParticipanteResumo(2, 2, hoje.minusDays(10)),
                new PessoaParticipanteResumo(3, 3, hoje.minusDays(10)),
                new PessoaParticipanteResumo(4, 2, null)));
        when(repository.findPrimeiraMatriculaPorPessoa()).thenReturn(Map.of(
                1, hoje.minusDays(5), 2, hoje.minusDays(10), 3, hoje.minusDays(20), 4, hoje));

        var result = service.getEngajamentoAtividades();

        assertEquals(23L, result.impacto_eventos().total_participantes());
        assertEquals(30L, result.impacto_eventos().total_inscritos());
        assertEquals(3L, result.impacto_eventos().total_eventos());
        assertEquals(77L, result.impacto_eventos().adesao_media());
        assertEquals(2L, result.publico_externo().alcance());
        assertEquals(2L, result.publico_externo().convertidos());
        assertEquals("Secretaria B", result.secretaria_destaque().nome());
        assertEquals(3, result.performance_eventos().size());
        assertEquals("Educação", result.adesao_categorias().get(0).categoria());
        assertEquals("Praça", result.performance_publico().local());
        assertEquals(70L, result.meta_presenca());
    }

    @Test
    void retornaValoresVaziosQuandoNaoHaEventosNemParticipantes() {
        when(repository.findResumoEventosRealizadosAte(any())).thenReturn(List.of());
        when(repository.findParticipantesPresentesAte(any())).thenReturn(List.of());
        when(repository.findPrimeiraMatriculaPorPessoa()).thenReturn(Map.of());

        var result = service.getEngajamentoAtividades();

        assertEquals(0L, result.impacto_eventos().total_eventos());
        assertEquals(0L, result.publico_externo().taxa_matricula());
        assertNull(result.secretaria_destaque());
        assertNull(result.performance_publico());
        assertTrue(result.performance_eventos().isEmpty());
        assertTrue(result.adesao_categorias().isEmpty());
    }

    @Test
    void localSemPresentesNaoDividePorZero() {
        LocalDate hoje = LocalDate.now();
        when(repository.findResumoEventosRealizadosAte(any())).thenReturn(List.of(
                evento(1, "Encontro", hoje, "Sala", "Secretaria", "Grupo", 5, 0)));
        when(repository.findParticipantesPresentesAte(any())).thenReturn(List.of());
        when(repository.findPrimeiraMatriculaPorPessoa()).thenReturn(Map.of());

        var result = service.getEngajamentoAtividades();

        assertEquals(0L, result.performance_publico().percentual_acima_media());
        assertEquals(Boolean.TRUE, result.performance_eventos().get(0).abaixo_da_meta());
    }

    private EventoParticipacaoResumo evento(Integer id, String titulo, LocalDate data, String local,
            String secretaria, String categoria, long inscritos, long presentes) {
        return new EventoParticipacaoResumo(id, titulo, data, local, secretaria, categoria, inscritos, presentes);
    }
}
