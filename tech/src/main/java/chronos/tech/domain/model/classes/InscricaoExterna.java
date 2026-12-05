package chronos.tech.domain.model.classes;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;

import java.time.LocalDateTime;

@Entity(name = "inscricao_externa") @Table(name = "inscricao_externa")
@NoArgsConstructor
@Getter
@Setter
public class InscricaoExterna {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_inscricao")
    private Integer idInscricao;
    @Column(name = "id_evento", nullable = false)
    private Integer idEvento;
    @Column(name = "id_pessoa", nullable = false)
    private Integer idPessoa;
    @Column(name = "google_response_id", nullable = false)
    private String googleResponseId;
    @Column(name = "data_resposta", nullable = false)
    private LocalDateTime dataResposta;
}
