package chronos.tech.infrastructure.adapter.in.event;

import chronos.tech.application.event.InscricaoExternaConfirmadaEvent;
import chronos.tech.application.port.out.EmailNotificationPort;
import chronos.tech.domain.port.EventoRepository;
import chronos.tech.domain.port.PessoaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

import java.time.format.DateTimeFormatter;

@Component
@Slf4j
@RequiredArgsConstructor
public class InscricaoExternaNotificationListener {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final EventoRepository eventoRepository;
    private final PessoaRepository pessoaRepository;
    private final EmailNotificationPort emailNotificationPort;

    @Async("eventNotificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoConfirmar(InscricaoExternaConfirmadaEvent event) {
        var evento = eventoRepository.findById(event.eventoId().longValue()).orElse(null);
        var pessoa = pessoaRepository.findById(event.pessoaId().longValue()).orElse(null);
        if (evento == null || pessoa == null) return;

        // O nome veio de um formulário público: sempre escapar antes de colocar em HTML.
        String html = "<p>Olá, " + HtmlUtils.htmlEscape(pessoa.getNome()) + "!</p>"
                + "<p>Sua inscrição em <strong>" + HtmlUtils.htmlEscape(evento.getTitulo()) + "</strong> está confirmada.</p>"
                + "<p>Data: " + evento.getDataEvento().format(DATA)
                + "<br>Horário: " + evento.getHoraInicioEvento().format(HORA)
                + "<br>Local: " + HtmlUtils.htmlEscape(evento.getLocalEvento() == null ? "a confirmar" : evento.getLocalEvento())
                + "</p>";

        emailNotificationPort.enqueue("inscricao-" + evento.getIdEvento(), pessoa.getEmail(),
                "Inscrição confirmada: " + evento.getTitulo(), html);
    }
}