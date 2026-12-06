package chronos.tech.infrastructure.adapter.out.persistence;

import chronos.tech.domain.model.classes.Turma;
import chronos.tech.domain.model.enums.StatusTurma;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataTurmaRepository extends JpaRepository<Turma, Integer> {

    @Query("SELECT COUNT(t) FROM turma t WHERE t.statusTurma = :status")
    Long countByStatus(@Param("status") StatusTurma status);

    Optional<Turma> findByNomeTurma(String nomeTurma);
    boolean existsByNomeTurmaIgnoreCase(String nomeTurma);
    boolean existsByNomeTurmaIgnoreCaseAndIdTurmaNot(String nomeTurma, Integer idTurma);

    List<Turma> findByStatusTurma(StatusTurma statusTurma);
}
