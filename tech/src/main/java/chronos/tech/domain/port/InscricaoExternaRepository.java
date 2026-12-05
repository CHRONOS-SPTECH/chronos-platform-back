package chronos.tech.domain.port;

import chronos.tech.domain.model.classes.InscricaoExterna;

public interface InscricaoExternaRepository {
    boolean existsByEventoAndPessoa(Integer idEvento, Integer idPessoa);
    InscricaoExterna save(InscricaoExterna inscricao);
}
