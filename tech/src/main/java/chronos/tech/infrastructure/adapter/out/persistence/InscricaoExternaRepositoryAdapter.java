package chronos.tech.infrastructure.adapter.out.persistence;

import chronos.tech.domain.model.classes.InscricaoExterna;
import chronos.tech.domain.port.InscricaoExternaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InscricaoExternaRepositoryAdapter implements InscricaoExternaRepository {
    private final SpringDataInscricaoExternaRepository repository;

    @Override
    public boolean existsByEventoAndPessoa(Integer idEvento, Integer idPessoa) {
        return repository.existsByIdEventoAndIdPessoa(idEvento, idPessoa);
    }

    @Override
    public InscricaoExterna save(InscricaoExterna inscricao) {
        return repository.save(inscricao);
    }
}
