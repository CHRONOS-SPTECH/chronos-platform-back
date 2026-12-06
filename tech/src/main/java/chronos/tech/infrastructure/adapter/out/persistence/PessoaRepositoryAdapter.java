package chronos.tech.infrastructure.adapter.out.persistence;

import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.EventoDestinatario;
import chronos.tech.domain.port.PessoaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Component
@RequiredArgsConstructor
public class PessoaRepositoryAdapter implements PessoaRepository {

    private final SpringDataPessoaRepository repository;

    @Override
    public Pessoa save(Pessoa pessoa) {
        return repository.save(pessoa);
    }

    @Override
    public Optional<Pessoa> findById(Long id) {
        return repository.findById(id);
    }

    @Override
    public Page<Pessoa> findByTipoVinculo(String nomeVinculo, Pageable pageable) {
        return repository.findByTipoVinculo(nomeVinculo, pageable);
    }

    @Override
    public List<Pessoa> findInstrutoresAtivos() {
        return repository.findInstrutoresAtivos();
    }

    @Override
    public Page<Pessoa> findByTipoVinculoId(Integer idTipoVinculo, Pageable pageable) {
        return repository.findByTipoVinculoId(idTipoVinculo, pageable);
    }

    @Override
    public Long countTotal() {
        return repository.countTotal();
    }

    @Override
    public Long countByTipoVinculo(String nome) {
        return repository.countByTipoVinculo(nome);
    }

    @Override
    public Long countByTipoVinculoId(Integer id) { return repository.countByTipoVinculoId(id); }

    @Override
    public Long countMembrosAtivos() {
        return repository.countMembrosAtivos();
    }

    @Override
    public Long countMembros() { return repository.countMembros(); }

    @Override
    public List<Object[]> countByGenero() {
        return repository.countByGenero();
    }

    @Override
    public List<LocalDate> findAllDatasNascimento() {
        return repository.findAllDatasNascimento();
    }

    @Override
    public List<Object[]> findDatasNascimentoEGenero() {
        return repository.findDatasNascimentoEGenero();
    }

    @Override
    public Optional<Pessoa> findByNome(String nome) {
        return repository.findByNome(nome);
    }

    @Override
    public Optional<Pessoa> findByEmail(String email) {
        return repository.findByEmailIgnoreCase(email);
    }

    @Override
    public List<EventoDestinatario> findPublicoExternoAtivoSemMatricula() {
        return repository.findPublicoExternoAtivoSemMatricula();
    }

    @Override
    public List<Pessoa> findActiveStudents() { return repository.findActiveStudents(); }


}
