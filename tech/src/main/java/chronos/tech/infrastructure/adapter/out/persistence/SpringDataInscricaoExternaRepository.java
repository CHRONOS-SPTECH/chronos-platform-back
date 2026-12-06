package chronos.tech.infrastructure.adapter.out.persistence;

import chronos.tech.domain.model.classes.InscricaoExterna;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataInscricaoExternaRepository extends JpaRepository<InscricaoExterna, Integer> {
    boolean existsByIdEventoAndIdPessoa(Integer idEvento, Integer idPessoa);
}
