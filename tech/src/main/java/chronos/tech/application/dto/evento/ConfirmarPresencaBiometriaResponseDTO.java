package chronos.tech.application.dto.evento;

public record ConfirmarPresencaBiometriaResponseDTO(
        boolean correspondente,
        Integer id_pessoa,
        String nome,
        Double similaridade,
        double limite_similaridade,
        Boolean compareceu,
        String motivo
) { }
