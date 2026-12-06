package chronos.tech.application.service;


import chronos.tech.application.event.InscricaoExternaConfirmadaEvent;
import chronos.tech.application.port.out.GoogleFormsPort;
import chronos.tech.domain.model.classes.InscricaoExterna;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.ParticipacaoEvento;
import chronos.tech.domain.model.classes.TipoParticipacao;
import chronos.tech.domain.model.classes.compostas.ParticipacaoEventoId;
import chronos.tech.domain.port.InscricaoExternaRepository;
import chronos.tech.domain.port.PessoaRepository;
import chronos.tech.domain.port.TipoVinculoRepository;
import chronos.tech.domain.port.TipoParticipacaoRepository;
import chronos.tech.domain.port.ParticipacaoRepository;
import chronos.tech.domain.port.EventoRepository;
import jakarta.transaction.Transactional;
import java.util.regex.Pattern;
import java.util.Locale;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;



@Service
@Slf4j
@RequiredArgsConstructor
public class InscricaoExternaService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final PessoaRepository pessoaRepository;
    private final TipoVinculoRepository tipoVinculoRepository;
    private final TipoParticipacaoRepository tipoParticipacaoRepository;
    private final ParticipacaoRepository participacaoRepository;
    private final EventoRepository eventoRepository;
    private final InscricaoExternaRepository inscricaoRepository;
    private final ApplicationEventPublisher eventPublisher;

    /** Só mexe no banco (sem chamar o Google). Devolve true se criou uma inscrição nova. */
    @Transactional
    public boolean registrar(Integer eventoId, GoogleFormsPort.RespostaFormulario resposta) {
        String nome = resposta.nome() == null ? "" : resposta.nome().trim();
        String email = resposta.email() == null ? "" : resposta.email().trim().toLowerCase(Locale.ROOT);
        String telefone = resposta.telefone() == null ? "" : resposta.telefone().replaceAll("\\D", "");

        // O Google não valida nada por nós: quem valida é o backend.
        var falhas = new ArrayList<String>();
        if (resposta.responseId() == null || resposta.responseId().isBlank()) falhas.add("responseId ausente");
        if (resposta.enviadaEm() == null) falhas.add("data de envio ausente");
        if (nome.isEmpty()) falhas.add("nome vazio");
        else if (nome.length() > 150) falhas.add("nome acima de 150 caracteres");
        if (email.isEmpty()) falhas.add("e-mail vazio");
        else if (email.length() > 254) falhas.add("e-mail acima de 254 caracteres");
        else if (!EMAIL.matcher(email).matches()) falhas.add("formato de e-mail inválido");
        if (telefone.length() < 10 || telefone.length() > 11) falhas.add("telefone fora do tamanho esperado (10 ou 11 dígitos)");
        if (!falhas.isEmpty()) {
            log.warn("Resposta {} do Google ignorada: validações falharam: {}", resposta.responseId(), String.join(", ", falhas));
            return false;
        }

        Pessoa pessoa = pessoaRepository.findByEmail(email)
                .orElseGet(() -> novoPublicoExterno(nome, email, telefone));

        if (resposta.aceitaEmail() && !Boolean.TRUE.equals(pessoa.getAceitaEmailAutomatico())) {
            pessoa.setAceitaEmailAutomatico(true);
            pessoa.setDataConsentimentoEmail(resposta.enviadaEm());   // prova do consentimento (LGPD)
        } else if (resposta.aceitaEmail() && pessoa.getDataConsentimentoEmail() == null) {
            pessoa.setDataConsentimentoEmail(resposta.enviadaEm());
        }
        pessoa = pessoaRepository.save(pessoa);

        boolean novaInscricao = !inscricaoRepository.existsByEventoAndPessoa(eventoId, pessoa.getIdPessoa());
        if (novaInscricao) {
            var inscricao = new InscricaoExterna();
            inscricao.setIdEvento(eventoId);
            inscricao.setIdPessoa(pessoa.getIdPessoa());
            inscricao.setGoogleResponseId(resposta.responseId());
            inscricao.setDataResposta(resposta.enviadaEm());
            inscricaoRepository.save(inscricao);
        }

        if (participacaoRepository.findByEventoIdEventoAndPessoaIdPessoa(eventoId, pessoa.getIdPessoa()).isEmpty()) {
            TipoParticipacao tipoParticipacao = tipoParticipacaoRepository.findByDescricao("Assistente")
                    .orElseThrow(() -> new IllegalStateException("Tipo de participação 'Assistente' não existe"));
            var participacao = new ParticipacaoEvento();
            participacao.setId(new ParticipacaoEventoId(eventoId, pessoa.getIdPessoa()));
            participacao.setEvento(eventoRepository.findById(eventoId.longValue())
                    .orElseThrow(() -> new IllegalStateException("Evento não encontrado: " + eventoId)));
            participacao.setPessoa(pessoa);
            participacao.setIdTipoParticipacao(tipoParticipacao);
            participacao.setCompareceu(null);
            participacaoRepository.save(participacao);
        }

        if (novaInscricao) {
            eventPublisher.publishEvent(new InscricaoExternaConfirmadaEvent(eventoId, pessoa.getIdPessoa()));
        }
        return novaInscricao;
    }

    private Pessoa novoPublicoExterno(String nome, String email, String telefone) {
        var pessoa = new Pessoa();
        pessoa.setNome(nome);
        pessoa.setEmail(email);
        pessoa.setTelefone(telefone);
        pessoa.setBolsista(false);                                     // coluna NOT NULL
        pessoa.setTipoVinculo(tipoVinculoRepository.findByNome("Público Externo")
                .orElseThrow(() -> new IllegalStateException("Vínculo 'Público Externo' não existe")));
        return pessoa;
    }
}
