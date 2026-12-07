package chronos.tech.application.service;

import chronos.tech.application.port.out.GoogleFormsPort;
import chronos.tech.application.port.in.FormularioExternoUseCase;
import chronos.tech.domain.model.classes.Evento;
import chronos.tech.domain.port.EventoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class FormularioExternoService implements FormularioExternoUseCase {

    private final ObjectProvider<GoogleFormsPort> google;   // vazio quando chronos.google.enabled=false
    private final EventoRepository eventoRepository;

    /** Cria o formulário do evento se ainda não existir e devolve o link. Nunca lança exceção. */
    public Optional<String> garantirFormulario(Integer eventoId) {
        GoogleFormsPort api = google.getIfAvailable();
        if (api == null) {
            log.info("Google Forms desligado (chronos.google.enabled=false)");
            return Optional.empty();
        }
        try {
            Evento evento = eventoRepository.findById(eventoId.longValue()).orElseThrow();
            if (evento.getGoogleFormUrl() != null) {
                return Optional.of(evento.getGoogleFormUrl());      // já existe: não cria outro
            }
            var criado = api.criarFormularioInscricao(evento.getTitulo(), evento.getDescricao());
            eventoRepository.salvarFormularioGoogle(eventoId, criado.formId(), criado.urlResposta());
            return Optional.of(criado.urlResposta());
        } catch (Exception e) {
            log.error("Não foi possível criar o formulário do evento {}", eventoId, e);
            return Optional.empty();
        }
    }
}
