package chronos.tech.ServiceTest;

import chronos.tech.application.port.out.GoogleFormsPort;
import chronos.tech.application.service.InscricaoExternaService;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.port.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

@ExtendWith(MockitoExtension.class)
class InscricaoExternaServiceTest {
    @Mock private PessoaRepository pessoas;
    @Mock private TipoVinculoRepository vinculos;
    @Mock private TipoParticipacaoRepository tiposParticipacao;
    @Mock private ParticipacaoRepository participacoes;
    @Mock private EventoRepository eventos;
    @Mock private InscricaoExternaRepository inscricoes;
    @Mock private ApplicationEventPublisher publisher;
    @InjectMocks private InscricaoExternaService service;

    @Test
    void ignoraRespostaInvalidaAntesDeConsultarBanco() {
        assertFalse(service.registrar(3, new GoogleFormsPort.RespostaFormulario(
                " ", null, "", "sem-email", "12", false)));
        verifyNoInteractions(pessoas, vinculos, tiposParticipacao, participacoes, eventos, inscricoes, publisher);
    }

    @Test
    void criaPessoaInscricaoEParticipacaoComConsentimento() {
        TipoVinculo externo = new TipoVinculo();
        TipoParticipacao assistente = new TipoParticipacao();
        Evento evento = new Evento();
        LocalDateTime sent = LocalDateTime.of(2026, 12, 7, 10, 0);
        when(pessoas.findByEmail("ana@example.com")).thenReturn(Optional.empty());
        when(vinculos.findByNome("Público Externo")).thenReturn(Optional.of(externo));
        when(pessoas.save(any(Pessoa.class))).thenAnswer(invocation -> {
            Pessoa p = invocation.getArgument(0); p.setIdPessoa(12); return p;
        });
        when(inscricoes.existsByEventoAndPessoa(3, 12)).thenReturn(false);
        when(participacoes.findByEventoIdEventoAndPessoaIdPessoa(3, 12)).thenReturn(Optional.empty());
        when(tiposParticipacao.findByDescricao("Assistente")).thenReturn(Optional.of(assistente));
        when(eventos.findById(3L)).thenReturn(Optional.of(evento));

        boolean created = service.registrar(3, new GoogleFormsPort.RespostaFormulario(
                "response-1", sent, " Ana ", " ANA@EXAMPLE.COM ", "(11) 98765-4321", true));

        assertTrue(created);
        verify(pessoas).save(argThat(p -> p.getNome().equals("Ana") && p.getEmail().equals("ana@example.com")
                && p.getTelefone().equals("11987654321") && Boolean.TRUE.equals(p.getAceitaEmailAutomatico())
                && p.getDataConsentimentoEmail().equals(sent)));
        verify(inscricoes).save(any(InscricaoExterna.class));
        verify(participacoes).save(any(ParticipacaoEvento.class));
        verify(publisher).publishEvent((Object) any());
    }

    @Test
    void evitaDuplicarInscricaoEParticipacaoExistente() {
        Pessoa pessoa = new Pessoa(); pessoa.setIdPessoa(12); pessoa.setAceitaEmailAutomatico(true);
        when(pessoas.findByEmail("ana@example.com")).thenReturn(Optional.of(pessoa));
        when(pessoas.save(pessoa)).thenReturn(pessoa);
        when(inscricoes.existsByEventoAndPessoa(3, 12)).thenReturn(true);
        when(participacoes.findByEventoIdEventoAndPessoaIdPessoa(3, 12)).thenReturn(Optional.of(new ParticipacaoEvento()));

        assertFalse(service.registrar(3, resposta()));
        verify(inscricoes, never()).save(any());
        verify(participacoes, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void informaQuandoTipoParticipacaoOuEventoNaoExiste() {
        Pessoa pessoa = new Pessoa(); pessoa.setIdPessoa(12);
        when(pessoas.findByEmail("ana@example.com")).thenReturn(Optional.of(pessoa));
        when(pessoas.save(pessoa)).thenReturn(pessoa);
        when(inscricoes.existsByEventoAndPessoa(3, 12)).thenReturn(true);
        when(participacoes.findByEventoIdEventoAndPessoaIdPessoa(3, 12)).thenReturn(Optional.empty());
        when(tiposParticipacao.findByDescricao("Assistente")).thenReturn(Optional.empty());
        assertThrows(IllegalStateException.class, () -> service.registrar(3, resposta()));
    }

    private GoogleFormsPort.RespostaFormulario resposta() {
        return new GoogleFormsPort.RespostaFormulario("response-2", LocalDateTime.now(), "Ana",
                "ana@example.com", "11987654321", false);
    }
}
