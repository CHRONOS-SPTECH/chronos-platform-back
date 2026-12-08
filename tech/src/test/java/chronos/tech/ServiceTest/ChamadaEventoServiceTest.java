package chronos.tech.ServiceTest;

import chronos.tech.application.dto.evento.AtualizarChamadaEventoRequestDTO;
import chronos.tech.application.dto.evento.ConfirmarPresencaBiometriaRequestDTO;
import chronos.tech.application.service.ChamadaEventoService;
import chronos.tech.domain.model.classes.Evento;
import chronos.tech.domain.model.classes.ParticipacaoEvento;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.TipoVinculo;
import chronos.tech.domain.port.EventoRepository;
import chronos.tech.domain.port.ParticipacaoRepository;
import chronos.tech.application.port.out.CryptoPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChamadaEventoServiceTest {
    @Mock private EventoRepository eventos;
    @Mock private ParticipacaoRepository participacoes;
    @Mock private CryptoPort crypto;
    @InjectMocks private ChamadaEventoService service;
    private Evento evento;

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Sao_Paulo");

    @BeforeEach
    void setup() {
        evento = new Evento(); evento.setDataEvento(LocalDate.now(BUSINESS_ZONE));
        when(eventos.findById(1L)).thenReturn(Optional.of(evento));
    }

    @Test
    void consultaEAtualizaPresencasDeAlunosEPublicoExterno() {
        ParticipacaoEvento aluno = participacao(10, "Membro");
        ParticipacaoEvento externo = participacao(11, "Público Externo");
        when(participacoes.findByEventoIdEvento(1)).thenReturn(List.of(aluno, externo));

        var before = service.getChamada(1);
        assertEquals(1, before.alunos().size());
        assertEquals(1, before.publico_externo().size());
        assertTrue(before.pode_editar());

        service.atualizarChamada(1, new AtualizarChamadaEventoRequestDTO(List.of(
                new AtualizarChamadaEventoRequestDTO.MarcacaoDTO(10, false, "  doença  "),
                new AtualizarChamadaEventoRequestDTO.MarcacaoDTO(11, false, "sem justificativa"))));

        assertEquals("doença", aluno.getJustificativa());
        assertNull(externo.getJustificativa());
        verify(participacoes, times(2)).save(any());
    }

    @Test
    void rejeitaAtualizacaoForaDoPrazoPessoaNaoInscritaEJustificativaLonga() {
        evento.setDataEvento(LocalDate.now(BUSINESS_ZONE).minusDays(31));
        assertThrows(ResponseStatusException.class, () -> service.atualizarChamada(1,
                new AtualizarChamadaEventoRequestDTO(List.of())));
        evento.setDataEvento(LocalDate.now(BUSINESS_ZONE));
        when(participacoes.findByEventoIdEvento(1)).thenReturn(List.of());
        assertThrows(ResponseStatusException.class, () -> service.atualizarChamada(1,
                new AtualizarChamadaEventoRequestDTO(List.of(
                        new AtualizarChamadaEventoRequestDTO.MarcacaoDTO(99, false, null)))));
        ParticipacaoEvento aluno = participacao(10, "Membro");
        when(participacoes.findByEventoIdEvento(1)).thenReturn(List.of(aluno));
        assertThrows(ResponseStatusException.class, () -> service.atualizarChamada(1,
                new AtualizarChamadaEventoRequestDTO(List.of(
                        new AtualizarChamadaEventoRequestDTO.MarcacaoDTO(10, false, "x".repeat(501))))));
    }

    @Test
    void biometriaSemCadastroOuForaDoPrazoNaoConfirma() {
        when(participacoes.findByEventoIdEvento(1)).thenReturn(List.of(participacao(10, "Membro")));
        var result = service.confirmarPresencaBiometria(1,
                new ConfirmarPresencaBiometriaRequestDTO(List.of(1.0, 0.0)));
        assertFalse(result.correspondente());
        assertEquals("nenhuma_biometria_cadastrada", result.motivo());

        evento.setDataEvento(LocalDate.now(BUSINESS_ZONE).plusDays(1));
        assertThrows(ResponseStatusException.class, () -> service.confirmarPresencaBiometria(1,
                new ConfirmarPresencaBiometriaRequestDTO(List.of(1.0))));
        evento.setDataEvento(LocalDate.now(BUSINESS_ZONE));
        assertThrows(ResponseStatusException.class, () -> service.confirmarPresencaBiometria(1,
                new ConfirmarPresencaBiometriaRequestDTO(List.of(Double.NaN))));
    }

    @Test
    void confirmaMelhorCorrespondenciaETrataFalhaDeDescriptografia() {
        ParticipacaoEvento matched = participacao(10, "Ana");
        matched.getPessoa().setBiometriaFacial("cipher");
        when(participacoes.findByEventoIdEvento(1)).thenReturn(List.of(matched));
        when(crypto.decrypt("cipher")).thenReturn("[1.0,0.0]");
        var result = service.confirmarPresencaBiometria(1,
                new ConfirmarPresencaBiometriaRequestDTO(List.of(1.0, 0.0)));
        assertTrue(result.correspondente());
        assertEquals(10, result.id_pessoa());
        assertTrue(matched.getCompareceu());

        when(crypto.decrypt("cipher")).thenThrow(new IllegalStateException("decrypt failed"));
        assertThrows(ResponseStatusException.class, () -> service.confirmarPresencaBiometria(1,
                new ConfirmarPresencaBiometriaRequestDTO(List.of(1.0, 0.0))));
    }

    private ParticipacaoEvento participacao(Integer id, String vinculoNome) {
        Pessoa pessoa = new Pessoa(); pessoa.setIdPessoa(id); pessoa.setNome("Pessoa " + id);
        TipoVinculo vinculo = new TipoVinculo(); vinculo.setNome_vinculo(vinculoNome); pessoa.setTipoVinculo(vinculo);
        ParticipacaoEvento participacao = new ParticipacaoEvento(); participacao.setPessoa(pessoa);
        return participacao;
    }
}
