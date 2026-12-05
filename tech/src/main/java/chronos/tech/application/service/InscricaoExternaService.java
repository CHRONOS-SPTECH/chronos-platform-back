package chronos.tech.application.service;


import chronos.tech.application.event.InscricaoExternaConfirmadaEvent;
import chronos.tech.application.port.out.GoogleFormsPort;
import chronos.tech.domain.model.classes.InscricaoExterna;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.port.InscricaoExternaRepository;
import chronos.tech.domain.port.PessoaRepository;
import chronos.tech.domain.port.TipoVinculoRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.constraints.Pattern;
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
    private final InscricaoExternaRepository inscricaoRepository;
    private final ApplicationEventPublisher eventPublisher;

    /** Só mexe no banco (sem chamar o Google). Devolve true se criou uma inscrição nova. */
    @Transactional
    public boolean registrar(Integer eventoId, GoogleFormsPort.RespostaFormulario resposta) {
        String nome = resposta.nome().trim();
        String email = resposta.email().trim().toLowerCase();
        String telefone = resposta.telefone().replaceAll("\\D", "");

        // O Google não valida nada por nós: quem valida é o backend.
        if (nome.isEmpty() || nome.length() > 150 || email.length() > 254
                || !EMAIL.matcher(email).matches() || telefone.length() < 10 || telefone.length() > 11) {
            log.warn("Resposta {} do Google ignorada: dados inválidos", resposta.responseId()); // sem dados pessoais no log
            return false;
        }

        Pessoa pessoa = pessoaRepository.findByEmail(email)
                .orElseGet(() -> novoPublicoExterno(nome, email, telefone));

        if (resposta.aceitaEmail() && !Boolean.TRUE.equals(pessoa.getAceitaEmailAutomatico())) {
            pessoa.setAceitaEmailAutomatico(true);
            pessoa.setDataConsentimentoEmail(resposta.enviadaEm());   // prova do consentimento (LGPD)
        }
        pessoa = pessoaRepository.save(pessoa);

        if (inscricaoRepository.existsByEventoAndPessoa(eventoId, pessoa.getIdPessoa())) {
            return false;                                              // já inscrita neste evento
        }

        var inscricao = new InscricaoExterna();
        inscricao.setIdEvento(eventoId);
        inscricao.setIdPessoa(pessoa.getIdPessoa());
        inscricao.setGoogleResponseId(resposta.responseId());
        inscricao.setDataResposta(resposta.enviadaEm());
        inscricaoRepository.save(inscricao);

        eventPublisher.publishEvent(new InscricaoExternaConfirmadaEvent(eventoId, pessoa.getIdPessoa()));
        return true;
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