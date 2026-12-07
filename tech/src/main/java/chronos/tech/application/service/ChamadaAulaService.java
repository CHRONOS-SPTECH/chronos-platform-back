package chronos.tech.application.service;

import chronos.tech.application.dto.chamada.ChamadaAulaRequestDTO;
import chronos.tech.application.dto.chamada.ListaChamadaAulaRequestDTO;
import chronos.tech.application.dto.chamada.ChamadaAulaResponseDTO;
import chronos.tech.application.mapper.ChamadaAulaMapper;
import chronos.tech.application.port.in.ChamadaAulaUseCase;
import chronos.tech.domain.model.classes.Aula;
import chronos.tech.domain.model.classes.ChamadaAula;
import chronos.tech.domain.model.classes.Turma;
import chronos.tech.domain.model.enums.StatusAula;
import chronos.tech.domain.port.AulaRepository;
import chronos.tech.domain.port.ChamadaAulaRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.cache.annotation.CacheEvict;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ChamadaAulaService implements ChamadaAulaUseCase {
    private final ChamadaAulaRepository repository;
    private final ChamadaAulaMapper mapper;
    private final AulaRepository aulaRepository;

    public List<ChamadaAulaResponseDTO> getAllChamadas() { return repository.findAll().stream().map(mapper::toResponse).toList(); }
    public ChamadaAulaResponseDTO getChamada(Long id) { return mapper.toResponse(repository.findById(id).orElseThrow(() -> new RuntimeException("Chamada nao encontrada: " + id))); }
    @CacheEvict(cacheNames = "aulas-detalhadas", allEntries = true)
    public ChamadaAulaResponseDTO saveChamada(ChamadaAulaRequestDTO dto) { return mapper.toResponse(repository.save(mapper.toModel(dto))); }
    @CacheEvict(cacheNames = "aulas-detalhadas", allEntries = true)
    public ChamadaAulaResponseDTO updateChamada(Long id, ChamadaAulaRequestDTO dto) { ChamadaAula c = repository.findById(id).orElseThrow(() -> new RuntimeException("Chamada nao encontrada: " + id)); mapper.updateFromDto(dto, c); c.setJustificativa(dto.justificativa()); return mapper.toResponse(repository.save(c)); }
    @CacheEvict(cacheNames = "aulas-detalhadas", allEntries = true)
    public void deleteChamada(Long id) { repository.deleteById(id); }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "aulas-detalhadas", allEntries = true)
    public List<ChamadaAulaResponseDTO> saveListaChamada(ListaChamadaAulaRequestDTO dto) {

        List<ChamadaAula> chamadas = dto.alunos().stream().map(aluno -> {
            ChamadaAulaRequestDTO individualDto = new ChamadaAulaRequestDTO(
                    Long.valueOf(dto.id_aula()),
                    aluno.id_pessoa(),
                    aluno.compareceu(),
                    aluno.justificativa()
            );
            return mapper.toModel(individualDto);
        }).toList();

        List<ChamadaAula> chamadasSalvas = repository.saveAll(chamadas);

        return chamadasSalvas.stream()
                .map(mapper::toResponse)
                .toList();
    }

    public List<ChamadaAulaResponseDTO> getChamadasByAula(Long id_aula) {
        return repository.findByAulaIdAula(id_aula).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    public boolean isAulaAssignedToInstrutor(Long idAula, Integer idPessoa) {
        if (idAula == null || idAula < 1 || idAula > Integer.MAX_VALUE || idPessoa == null) {
            return false;
        }
        return aulaRepository.findById(idAula.intValue())
                .map(Aula::getInstrutor)
                .map(instrutor -> idPessoa.equals(instrutor.getIdPessoa()))
                .orElse(false);
    }
}
