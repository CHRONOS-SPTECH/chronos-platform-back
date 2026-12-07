package chronos.tech.ServiceTest;

import chronos.tech.application.dto.turma.DecisaoFormacaoRequestDTO;
import chronos.tech.application.service.FormacaoTurmaService;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.model.classes.compostas.MatriculaTurmaId;
import chronos.tech.domain.port.*;
import chronos.tech.infrastructure.security.CustomUserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FormacaoTurmaServiceTest {
    @Mock private AvaliacaoFormacaoTurmaRepository avaliacoes;
    @Mock private MatriculaTurmaRepository matriculas;
    @Mock private PessoaRepository pessoas;
    @Mock private TipoVinculoRepository tipos;
    @InjectMocks private FormacaoTurmaService service;

    @AfterEach void limparContexto() { SecurityContextHolder.clearContext(); }

    @Test
    void criaAvaliacaoPendenteSomenteParaProvacionistasAindaNaoListados() {
        Turma turma = new Turma(); turma.setIdTurma(2);
        Pessoa provacionista = pessoa(4, "Provacionista");
        Pessoa membro = pessoa(5, "Membro");
        MatriculaTurma a = matricula(turma, provacionista);
        MatriculaTurma b = matricula(turma, membro);
        when(matriculas.findByTurmaIdTurma(2)).thenReturn(List.of(a, b));
        when(avaliacoes.findById(any())).thenReturn(Optional.empty());

        service.criarPendencias(turma);

        verify(avaliacoes).save(any(AvaliacaoFormacaoTurma.class));
    }

    @Test
    void aprovaProvacionistaAtualizaVinculoERegistraDecisor() {
        Pessoa aluno = pessoa(4, "Provacionista");
        AvaliacaoFormacaoTurma avaliacao = avaliacao(aluno);
        when(avaliacoes.findById(any())).thenReturn(Optional.of(avaliacao));
        when(tipos.findByNome("Membro")).thenReturn(Optional.of(tipo(2, "Membro")));
        when(avaliacoes.save(avaliacao)).thenReturn(avaliacao);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(30);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new CustomUserPrincipal(usuario, List.of()), null));

        var result = service.decidir(2L, 4L, new DecisaoFormacaoRequestDTO(true, "Aprovado"));

        assertEquals("APROVADO", result.status());
        assertEquals(30, result.id_usuario_decisor());
        assertEquals("Membro", aluno.getTipoVinculo().getNome_vinculo());
        assertNotNull(aluno.getDataMembro());
        verify(pessoas).save(aluno);
    }

    @Test
    void rejeitaFormandoEImpedeRepeticaoDaDecisao() {
        AvaliacaoFormacaoTurma avaliacao = avaliacao(pessoa(4, "Provacionista"));
        when(avaliacoes.findById(any())).thenReturn(Optional.of(avaliacao));
        when(avaliacoes.save(avaliacao)).thenReturn(avaliacao);
        var result = service.decidir(2L, 4L, new DecisaoFormacaoRequestDTO(false, null));
        assertEquals("REPROVADO", result.status());
        assertNull(result.id_usuario_decisor());
        avaliacao.setStatusAvaliacao("APROVADO");
        assertThrows(ResponseStatusException.class, () -> service.decidir(2L, 4L,
                new DecisaoFormacaoRequestDTO(false, null)));
    }

    @Test
    void listaComLimiteDePaginaEInformaIdsInvalidos() {
        when(avaliacoes.findByTurmaIdTurma(eq(2), any())).thenAnswer(invocation -> {
            assertEquals(100, invocation.getArgument(1, org.springframework.data.domain.Pageable.class).getPageSize());
            return new PageImpl<>(List.of());
        });
        service.listar(2L, PageRequest.of(0, 500));
        assertThrows(ResponseStatusException.class, () -> service.listar(Long.MAX_VALUE, PageRequest.of(0, 10)));
        assertThrows(ResponseStatusException.class, () -> service.decidir(Long.MAX_VALUE, 1L,
                new DecisaoFormacaoRequestDTO(false, null)));
    }

    private Pessoa pessoa(Integer id, String nomeVinculo) {
        Pessoa pessoa = new Pessoa(); pessoa.setIdPessoa(id); pessoa.setTipoVinculo(tipo(1, nomeVinculo)); return pessoa;
    }
    private TipoVinculo tipo(Integer id, String name) {
        TipoVinculo tipo = new TipoVinculo(); tipo.setIdTipoVinculo(id); tipo.setNome_vinculo(name); return tipo;
    }
    private MatriculaTurma matricula(Turma turma, Pessoa pessoa) {
        MatriculaTurma m = new MatriculaTurma(); m.setTurma(turma); m.setPessoa(pessoa); return m;
    }
    private AvaliacaoFormacaoTurma avaliacao(Pessoa pessoa) {
        AvaliacaoFormacaoTurma a = new AvaliacaoFormacaoTurma(); a.setTurma(new Turma()); a.getTurma().setIdTurma(2);
        a.setPessoa(pessoa); return a;
    }
}
