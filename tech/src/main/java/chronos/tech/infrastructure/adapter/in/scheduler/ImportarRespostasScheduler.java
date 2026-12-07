package chronos.tech.infrastructure.adapter.in.scheduler;

import chronos.tech.application.port.out.GoogleFormsPort;
import chronos.tech.application.service.InscricaoExternaService;
import chronos.tech.domain.model.classes.Evento;
import chronos.tech.domain.port.EventoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

@Component
@Slf4j
@ConditionalOnProperty(name = "chronos.google.enabled", havingValue = "true", matchIfMissing = false)
public class ImportarRespostasScheduler {

    private final EventoRepository eventoRepository;
    private final GoogleFormsPort google;
    private final InscricaoExternaService inscricaoService;

    public ImportarRespostasScheduler(EventoRepository eventoRepository, GoogleFormsPort google, InscricaoExternaService inscricaoService) {
        this.eventoRepository = eventoRepository;
        this.google = google;
        this.inscricaoService = inscricaoService;
    }

    // Sem @Transactional aqui de propósito: a chamada ao Google é lenta e não deve segurar conexão do banco.
    @Scheduled(fixedDelayString = "${chronos.google.poll-interval-ms:120000}", initialDelay = 30_000)
    public void importar() {
        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        for (Evento evento : eventoRepository.findComFormularioAberto(hoje)) {
            try {
                int novas = 0;
                for (var resposta : google.buscarRespostas(evento.getGoogleFormId())) {
                    try {
                        if (inscricaoService.registrar(evento.getIdEvento(), resposta)) novas++;
                    } catch (DataIntegrityViolationException jaExiste) {
                        // duas leituras ao mesmo tempo: o UNIQUE do banco barrou a duplicata, tudo certo
                    }
                }
                if (novas > 0) log.info("Evento {}: {} nova(s) inscrição(ões)", evento.getIdEvento(), novas);
            } catch (Exception e) {
                log.error("Falha ao ler as respostas do evento {}", evento.getIdEvento(), e);
            }
        }
    }
}