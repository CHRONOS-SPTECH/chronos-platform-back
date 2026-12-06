package chronos.tech.infrastructure.adapter.in.event;

import chronos.tech.application.dto.notification.EventoEmailData;
import chronos.tech.application.event.EventoCriadoEvent;
import chronos.tech.application.port.out.EmailNotificationPort;
import chronos.tech.application.service.EventoEmailTemplateRenderer;
import chronos.tech.application.service.EventoNotificationDataService;
import chronos.tech.application.service.FormularioExternoService;
import chronos.tech.domain.model.classes.EventoDestinatario;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class EventoCriadoNotificationListener {
    private final EventoNotificationDataService dataService;
    private final EventoEmailTemplateRenderer templateRenderer;
    private final EmailNotificationPort emailNotificationPort;
    private final FormularioExternoService formularioExternoService;

    @Async("eventNotificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoCriarEvento(EventoCriadoEvent event) {
        EventoEmailData dados = dataService.carregarDados(event.eventoId());

        String linkInscricao = dados.incluirPublicoExterno()
                ? formularioExternoService.garantirFormulario(dados.eventoId()).orElse(null)
                : null;

        // Alunos já recebem o evento pela turma; o formulário é só para o público externo.
        int ok = enfileirar(dados, dados.destinatarios(), null);
        if (linkInscricao != null) {
            ok += enfileirar(dados, dados.destinatariosExternos(), linkInscricao);
        } else if (dados.incluirPublicoExterno() && !dados.destinatariosExternos().isEmpty()) {
            log.error("E-mails de inscrição externa do evento {} não enviados: formulário indisponível", dados.eventoId());
        }
        log.info("Notificações do evento {}: {} enfileiradas", dados.eventoId(), ok);
    }

    private int enfileirar(EventoEmailData dados, List<EventoDestinatario> destinatarios, String linkInscricao) {
        String assunto = "Novo evento: " + dados.titulo();
        int enfileirados = 0;
        for (EventoDestinatario destinatario : destinatarios) {
            try {
                String html = templateRenderer.render(dados, destinatario.nome(), linkInscricao);
                emailNotificationPort.enqueue("evento-" + dados.eventoId(), destinatario.email(), assunto, html);
                enfileirados++;
            } catch (Exception exception) {
                log.warn("Falha ao enfileirar e-mail do evento {} para um destinatário", dados.eventoId(), exception);
            }
        }
        return enfileirados;
    }
}
