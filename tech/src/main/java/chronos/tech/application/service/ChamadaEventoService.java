package chronos.tech.application.service;

import chronos.tech.application.dto.evento.AtualizarChamadaEventoRequestDTO;
import chronos.tech.application.dto.evento.EventoChamadaResponseDTO;
import chronos.tech.application.dto.evento.ConfirmarPresencaBiometriaRequestDTO;
import chronos.tech.application.dto.evento.ConfirmarPresencaBiometriaResponseDTO;
import chronos.tech.application.port.in.ChamadaEventoUseCase;
import chronos.tech.application.port.out.CryptoPort;
import chronos.tech.domain.model.classes.Evento;
import chronos.tech.domain.model.classes.ParticipacaoEvento;
import chronos.tech.domain.port.EventoRepository;
import chronos.tech.domain.port.ParticipacaoRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class ChamadaEventoService implements ChamadaEventoUseCase {
    private static final int PRAZO_EDICAO_DIAS = 30;
    private static final ZoneId FUSO_NEGOCIO = ZoneId.of("America/Sao_Paulo");
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    private final EventoRepository eventoRepository;
    private final ParticipacaoRepository participacaoRepository;
    private final CryptoPort cryptoPort;

    @Value("${biometria.similaridade-limite:0.85}")
    private double limiteSimilaridade;

    @Transactional
    public ConfirmarPresencaBiometriaResponseDTO confirmarPresencaBiometria(
            Integer eventoId, ConfirmarPresencaBiometriaRequestDTO request) {
        Evento evento = buscarEvento(eventoId);
        LocalDate hoje = LocalDate.now(FUSO_NEGOCIO);
        if (hoje.isBefore(evento.getDataEvento()) || hoje.isAfter(evento.getDataEvento().plusDays(PRAZO_EDICAO_DIAS))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A chamada só pode ser preenchida no dia do evento e editada por até 30 dias depois.");
        }
        List<Double> captura = request.vetorBiometrico();
        if (captura.stream().anyMatch(v -> !Double.isFinite(v))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O vetor biométrico contém valores inválidos.");
        }

        ParticipacaoEvento melhor = null;
        double melhorSimilaridade = -1;
        boolean possuiBiometria = false;
        for (ParticipacaoEvento participacao : participacaoRepository.findByEventoIdEvento(eventoId)) {
            var pessoa = participacao.getPessoa();
            String cifrada = pessoa.getBiometriaFacial();
            if (cifrada == null || cifrada.isBlank()) continue;
            possuiBiometria = true;
            try {
                String biometria = cryptoPort.decrypt(cifrada);
                List<Double> cadastrada = JSON_MAPPER.readValue(biometria,
                        JSON_MAPPER.getTypeFactory().constructCollectionType(ArrayList.class, Double.class));
                if (cryptoPort.needsReencryption(cifrada)) {
                    pessoa.setBiometriaFacial(cryptoPort.encrypt(biometria));
                }
                double score = similaridadeCosseno(captura, cadastrada);
                if (score > melhorSimilaridade) {
                    melhor = participacao;
                    melhorSimilaridade = score;
                }
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Não foi possível validar a biometria cadastrada.");
            }
        }
        if (!possuiBiometria) {
            return new ConfirmarPresencaBiometriaResponseDTO(false, null, null, null,
                    limiteSimilaridade, null, "nenhuma_biometria_cadastrada");
        }
        if (melhor == null || melhorSimilaridade < limiteSimilaridade) {
            return new ConfirmarPresencaBiometriaResponseDTO(false, null, null,
                    melhor == null ? null : melhorSimilaridade, limiteSimilaridade, null, "sem_correspondencia");
        }
        melhor.setCompareceu(true);
        melhor.setJustificativa(null);
        participacaoRepository.save(melhor);
        return new ConfirmarPresencaBiometriaResponseDTO(true, melhor.getPessoa().getIdPessoa(),
                melhor.getPessoa().getNome(), melhorSimilaridade, limiteSimilaridade, true, null);
    }

    private static double similaridadeCosseno(List<Double> a, List<Double> b) {
        if (a.size() != b.size() || a.isEmpty() || b.stream().anyMatch(v -> v == null || !Double.isFinite(v))) return -1;
        double produto = 0, normaA = 0, normaB = 0;
        for (int i = 0; i < a.size(); i++) {
            produto += a.get(i) * b.get(i);
            normaA += a.get(i) * a.get(i);
            normaB += b.get(i) * b.get(i);
        }
        if (normaA == 0 || normaB == 0) return -1;
        return produto / (Math.sqrt(normaA) * Math.sqrt(normaB));
    }

    @Transactional
    public EventoChamadaResponseDTO getChamada(Integer eventoId) {
        Evento evento = buscarEvento(eventoId);
        List<ParticipacaoEvento> participacoes = participacaoRepository.findByEventoIdEvento(eventoId);
        LocalDate hoje = LocalDate.now(FUSO_NEGOCIO);
        boolean podeEditar = !hoje.isBefore(evento.getDataEvento())
                && !hoje.isAfter(evento.getDataEvento().plusDays(PRAZO_EDICAO_DIAS));

        var alunos = participacoes.stream().filter(p -> !ehPublicoExterno(p))
                .map(ChamadaEventoService::toParticipante).toList();
        var externos = participacoes.stream().filter(ChamadaEventoService::ehPublicoExterno)
                .map(ChamadaEventoService::toParticipante).toList();
        return new EventoChamadaResponseDTO(eventoId, evento.getDataEvento(), podeEditar, alunos, externos);
    }

    @Transactional
    public EventoChamadaResponseDTO atualizarChamada(Integer eventoId, AtualizarChamadaEventoRequestDTO request) {
        Evento evento = buscarEvento(eventoId);
        LocalDate hoje = LocalDate.now(FUSO_NEGOCIO);
        if (hoje.isBefore(evento.getDataEvento())
                || hoje.isAfter(evento.getDataEvento().plusDays(PRAZO_EDICAO_DIAS))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A chamada só pode ser preenchida no dia do evento e editada por até 30 dias depois.");
        }

        Map<Integer, ParticipacaoEvento> participantes = participacaoRepository.findByEventoIdEvento(eventoId)
                .stream().collect(Collectors.toMap(p -> p.getPessoa().getIdPessoa(), Function.identity()));
        for (var marcacao : request.participantes()) {
            ParticipacaoEvento participacao = participantes.get(marcacao.id_pessoa());
            if (participacao == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A pessoa " + marcacao.id_pessoa() + " não está inscrita neste evento.");
            }
            participacao.setCompareceu(marcacao.compareceu());
            participacao.setJustificativa(!ehPublicoExterno(participacao) && !marcacao.compareceu()
                    ? normalizarJustificativa(marcacao.justificativa()) : null);
            participacaoRepository.save(participacao);
        }
        return getChamada(eventoId);
    }

    private Evento buscarEvento(Integer eventoId) {
        return eventoRepository.findById(eventoId.longValue())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento não encontrado."));
    }

    private static boolean ehPublicoExterno(ParticipacaoEvento participacao) {
        String vinculo = participacao.getPessoa().getTipoVinculo() == null
                ? "" : participacao.getPessoa().getTipoVinculo().getNome_vinculo();
        String normalizado = Normalizer.normalize(vinculo == null ? "" : vinculo, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
        return normalizado.equals("publico externo");
    }

    private static String normalizarJustificativa(String justificativa) {
        if (justificativa == null || justificativa.isBlank()) return null;
        String valor = justificativa.trim();
        if (valor.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A justificativa deve ter até 500 caracteres.");
        }
        return valor;
    }

    private static EventoChamadaResponseDTO.ParticipanteChamadaDTO toParticipante(ParticipacaoEvento participacao) {
        return new EventoChamadaResponseDTO.ParticipanteChamadaDTO(
                participacao.getPessoa().getIdPessoa(), participacao.getPessoa().getNome(),
                participacao.getCompareceu(), participacao.getJustificativa());
    }
}
