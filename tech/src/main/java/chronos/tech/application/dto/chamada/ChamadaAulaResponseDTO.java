package chronos.tech.application.dto.chamada;

public record ChamadaAulaResponseDTO(Long id_aula, Long id_pessoa, Boolean compareceu, String justificativa) {
    public ChamadaAulaResponseDTO(Long id_aula, Long id_pessoa, Boolean compareceu) {
        this(id_aula, id_pessoa, compareceu, null);
    }
}
