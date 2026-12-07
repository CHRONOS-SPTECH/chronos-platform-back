package chronos.tech.infrastructure.adapter.out.persistence;

import chronos.tech.domain.model.classes.MatriculaTurma;
import chronos.tech.domain.model.classes.compostas.MatriculaTurmaId;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.EventoDestinatario;
import chronos.tech.domain.model.enums.StatusTurma;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface SpringDataMatriculaTurmaRepository extends JpaRepository<MatriculaTurma, MatriculaTurmaId> {
    @EntityGraph(attributePaths = {"pessoa", "pessoa.tipoVinculo"})
    List<MatriculaTurma> findByTurmaIdTurma(Integer turmaId);
    List<MatriculaTurma> findByPessoaIdPessoa(Integer pessoaId);
    @EntityGraph(attributePaths = {"pessoa", "pessoa.tipoVinculo"})
    Page<MatriculaTurma> findByTurmaIdTurma(Integer turmaId, Pageable pageable);

    @Query(value = """
            SELECT DISTINCT p FROM pessoa p
            WHERE p.tipoVinculo.idTipoVinculo IN (2, 3, 4)
              AND p.dataSaida IS NULL
              AND (:busca = '' OR LOWER(p.nome) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(COALESCE(p.email, '')) LIKE LOWER(CONCAT('%', :busca, '%')))
            """,
            countQuery = """
            SELECT COUNT(p.idPessoa) FROM pessoa p
            WHERE p.tipoVinculo.idTipoVinculo IN (2, 3, 4)
              AND p.dataSaida IS NULL
              AND (:busca = '' OR LOWER(p.nome) LIKE LOWER(CONCAT('%', :busca, '%'))
                   OR LOWER(COALESCE(p.email, '')) LIKE LOWER(CONCAT('%', :busca, '%')))
            """)
    Page<Pessoa> findAlunos(@Param("busca") String busca, Pageable pageable);

    @Query(value = """
            SELECT p FROM pessoa p
            WHERE p.tipoVinculo.idTipoVinculo IN (2, 3, 4)
              AND p.dataSaida IS NULL
              AND NOT EXISTS (
                  SELECT m.id FROM matricula_turma m
                  WHERE m.pessoa = p AND m.turma.idTurma = :turmaId
              )
            """,
            countQuery = """
            SELECT COUNT(p.idPessoa) FROM pessoa p
            WHERE p.tipoVinculo.idTipoVinculo IN (2, 3, 4)
              AND p.dataSaida IS NULL
              AND NOT EXISTS (
                  SELECT m.id FROM matricula_turma m
                  WHERE m.pessoa = p AND m.turma.idTurma = :turmaId
              )
            """)
    Page<Pessoa> findAlunosDisponiveis(
            @Param("turmaId") Integer turmaId,
            Pageable pageable);

    @Query("""
            SELECT new chronos.tech.domain.model.classes.EventoDestinatario(p.nome, p.email)
            FROM matricula_turma m
            JOIN m.pessoa p
            JOIN m.turma t
            WHERE t.idTurma IN :turmaIds
              AND t.statusTurma = :status
              AND t.dataInicio <= :hoje
              AND p.dataSaida IS NULL
              AND p.email IS NOT NULL
              AND TRIM(p.email) <> ''
            """)
    List<EventoDestinatario> findDestinatariosAtivosEmTurmasIniciadas(
            @Param("turmaIds") List<Integer> turmaIds,
            @Param("status") StatusTurma status,
            @Param("hoje") LocalDate hoje
    );

    @EntityGraph(attributePaths = {"pessoa", "pessoa.tipoVinculo", "turma"})
    @Query("""
            SELECT m FROM matricula_turma m
            JOIN m.pessoa p
            JOIN m.turma t
            WHERE t.statusTurma = :status
              AND p.dataSaida IS NULL
              AND p.tipoVinculo.idTipoVinculo IN (2, 3, 4)
            """)
    List<MatriculaTurma> findActiveEnrollments(@Param("status") StatusTurma status);

    @Query("""
            SELECT COUNT(DISTINCT m) FROM matricula_turma m
            JOIN m.pessoa p JOIN m.turma t
            WHERE t.statusTurma = :status
              AND p.dataSaida IS NULL
              AND p.tipoVinculo.idTipoVinculo IN (2, 3, 4)
            """)
    long countActiveEnrollments(@Param("status") StatusTurma status);
}
