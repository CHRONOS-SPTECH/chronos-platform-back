package chronos.tech.infrastructure.adapter.in.event;

import chronos.tech.application.event.InscricaoExternaConfirmadaEvent;
import chronos.tech.application.port.out.EmailNotificationPort;
import chronos.tech.application.service.InscricaoExternaEmailTemplateRenderer;
import chronos.tech.domain.port.EventoRepository;
import chronos.tech.domain.port.PessoaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
@RequiredArgsConstructor
public class InscricaoExternaNotificationListener {

    private final EventoRepository eventoRepository;
    private final PessoaRepository pessoaRepository;
    private final EmailNotificationPort emailNotificationPort;
    private final InscricaoExternaEmailTemplateRenderer templateRenderer;

    @Async("eventNotificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoConfirmar(InscricaoExternaConfirmadaEvent event) {
        var evento = eventoRepository.findById(event.eventoId().longValue()).orElse(null);
        var pessoa = pessoaRepository.findById(event.pessoaId().longValue()).orElse(null);
        if (evento == null || pessoa == null) return;

        String html = templateRenderer.render(pessoa.getNome(), evento.getTitulo(), evento.getDataEvento(),
                evento.getHoraInicioEvento(), evento.getLocalEvento());

        emailNotificationPort.enqueue("inscricao-" + evento.getIdEvento(), pessoa.getEmail(),
                "Inscrição confirmada: " + evento.getTitulo(), html);
    }
}
