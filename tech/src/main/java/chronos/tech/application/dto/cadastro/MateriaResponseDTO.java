package chronos.tech.application.dto.cadastro;

import java.io.Serializable;

public record MateriaResponseDTO(Long id_materia, String nome, Long id_nivel) implements Serializable {
}
