package chronos.tech.infrastructure.adapter.out.persistence;

import chronos.tech.domain.model.classes.ParticipacaoEvento;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataParticipacaoRepository extends JpaRepository<ParticipacaoEvento, Long> {
    List<ParticipacaoEvento> findByEventoIdEvento(Integer eventoId);
    Optional<ParticipacaoEvento> findByEventoIdEventoAndPessoaIdPessoa(Integer eventoId, Integer pessoaId);
}
