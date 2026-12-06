package chronos.tech.infrastructure.adapter.out.persistence;

import chronos.tech.domain.model.classes.TipoParticipacao;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SpringDataTipoParticipacaoRepository extends JpaRepository<TipoParticipacao, Integer> {
    Optional<TipoParticipacao> findByDescricao(String descricao);
}
