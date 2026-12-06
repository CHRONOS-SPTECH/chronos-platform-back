package chronos.tech.ServiceTest;

import chronos.tech.domain.model.enums.StatusTurma;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatusTurmaContractTest {
    @Test
    void aceitaRotulosDoFrontEEmiteRotuloCanonico() {
        assertEquals(StatusTurma.NAO_INICIADA, StatusTurma.fromString("Não Iniciada"));
        assertEquals(StatusTurma.EM_ANDAMENTO, StatusTurma.fromString("Em Andamento"));
        assertEquals(StatusTurma.CONCLUIDA, StatusTurma.fromString("Concluída"));
        assertEquals(StatusTurma.INATIVA, StatusTurma.fromString("Inativa"));
        assertEquals("Não Iniciada", StatusTurma.NAO_INICIADA.toString());
    }
}
