package chronos.tech.application.dto.cadastro;

import java.io.Serializable;

public record TemaAulaResponseDTO(Long id_tema, String titulo_tema, Integer ordem_prevista,
                                  Long id_materia) implements Serializable {
}
