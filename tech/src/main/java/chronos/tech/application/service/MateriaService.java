package chronos.tech.application.service;

import chronos.tech.application.dto.cadastro.MateriaRequestDTO;
import chronos.tech.application.dto.cadastro.MateriaResponseDTO;
import chronos.tech.application.mapper.MateriaMapper;
import chronos.tech.application.port.in.MateriaUseCase;
import chronos.tech.domain.model.classes.Materia;
import chronos.tech.domain.port.MateriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class MateriaService implements MateriaUseCase {
    private final MateriaRepository repository;
    private final MateriaMapper mapper;

    @Override
    public List<MateriaResponseDTO> getAllMaterias() {
        return repository.findAll().stream().map(mapper::toResponse).toList();
    }

    @Override
    public MateriaResponseDTO getMateria(Long id) {
        Materia materia = repository.findById(id).orElseThrow(() -> new RuntimeException("Materia nao encontrada: " + id));
        return mapper.toResponse(materia);
    }

    @Override
    public MateriaResponseDTO saveMateria(MateriaRequestDTO materia) {
        if (repository.existsByNomeIgnoreCase(materia.nome().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma matéria com esse nome");
        }
        return mapper.toResponse(repository.save(mapper.toModel(materia)));
    }

    @Override
    public MateriaResponseDTO updateMateria(Long id, MateriaRequestDTO materia) {
        Materia existente = repository.findById(id).orElseThrow(() -> new RuntimeException("Materia nao encontrada: " + id));
        if (materia.nome() != null && repository.existsByNomeIgnoreCaseAndIdMateriaNot(materia.nome().trim(), existente.getIdMateria())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma matéria com esse nome");
        }
        mapper.updateFromDto(materia, existente);
        return mapper.toResponse(repository.save(existente));
    }

    @Override
    public void deleteMateria(Long id) {
        repository.deleteById(id);
    }
}
