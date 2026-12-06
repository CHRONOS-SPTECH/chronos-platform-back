package chronos.tech.application.service;

import chronos.tech.application.dto.cadastro.TemaAulaRequestDTO;
import chronos.tech.application.dto.cadastro.TemaAulaResponseDTO;
import chronos.tech.application.mapper.TemaAulaMapper;
import chronos.tech.application.port.in.TemaAulaUseCase;
import chronos.tech.domain.model.classes.TemaAula;
import chronos.tech.domain.port.TemaAulaRepository;
import chronos.tech.domain.port.MateriaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TemaAulaService implements TemaAulaUseCase {
    private final TemaAulaRepository repository;
    private final TemaAulaMapper mapper;
    private final MateriaRepository materiaRepository;

    @Override
    public List<TemaAulaResponseDTO> getAllTemas() {
        return repository.findAll().stream().map(mapper::toResponse).toList();
    }

    @Override
    public TemaAulaResponseDTO getTema(Long id) {
        TemaAula tema = repository.findById(id).orElseThrow(() -> new RuntimeException("Tema nao encontrado: " + id));
        return mapper.toResponse(tema);
    }

    @Override
    public TemaAulaResponseDTO saveTema(TemaAulaRequestDTO tema) {
        String titulo = tema.titulo_tema().trim();
        if (repository.findByTituloTema(titulo).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um tema com esse título");
        }
        var materias = materiaRepository.findAll();
        var materia = tema.id_materia() == null
                ? materias.stream().min(java.util.Comparator.comparing(Materia -> Materia.getIdMateria())).orElse(null)
                : materiaRepository.findById(tema.id_materia()).orElse(null);
        if (materia == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe uma matéria existente em id_materia");
        }
        int ordem = tema.ordem_prevista() == null
                ? repository.findAll().stream().filter(t -> t.getIdMateria() != null && t.getIdMateria().getIdMateria().equals(materia.getIdMateria()))
                    .map(TemaAula::getOrdemPrevista).filter(java.util.Objects::nonNull).max(Integer::compareTo).orElse(0) + 1
                : tema.ordem_prevista();
        TemaAula entidade = mapper.toModel(new TemaAulaRequestDTO(titulo, ordem, materia.getIdMateria().longValue()));
        entidade.setIdMateria(materia);
        return mapper.toResponse(repository.save(entidade));
    }

    @Override
    public TemaAulaResponseDTO updateTema(Long id, TemaAulaRequestDTO tema) {
        TemaAula existente = repository.findById(id).orElseThrow(() -> new RuntimeException("Tema nao encontrado: " + id));
        if (tema.titulo_tema() != null) repository.findByTituloTema(tema.titulo_tema().trim())
                .filter(outro -> !outro.getIdTema().equals(existente.getIdTema()))
                .ifPresent(outro -> { throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um tema com esse título"); });
        mapper.updateFromDto(tema, existente);
        return mapper.toResponse(repository.save(existente));
    }

    @Override
    public void deleteTema(Long id) {
        repository.deleteById(id);
    }
}
