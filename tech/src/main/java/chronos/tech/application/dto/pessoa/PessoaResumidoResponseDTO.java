package chronos.tech.application.dto.pessoa;

import java.io.Serializable;

public record PessoaResumidoResponseDTO(
        Integer id_pessoa,
        String nome,
        String url_foto_perfil
) implements Serializable {}
