package chronos.tech.domain.model.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum StatusTurma {
    NAO_INICIADA("Não Iniciada"),
    EM_ANDAMENTO("Em Andamento"),
    CONCLUIDA("Concluída"),
    INATIVA("Inativa");
    
    private final String displayName;
    
    StatusTurma(String displayName) {
        this.displayName = displayName;
    }
    
    @JsonValue
    @Override
    public String toString() {
        return displayName;
    }
    
    // Método para converter strings do banco para o enum
    @JsonCreator
    public static StatusTurma fromString(String value) {
        if (value == null) return null;
        String normalizado = value.trim();
        for (StatusTurma status : values()) {
            if (status.name().equalsIgnoreCase(normalizado) || status.displayName.equalsIgnoreCase(normalizado)) return status;
        }
        
        switch (normalizado) {
            case "Não Iniciada":
            case "Nao Iniciada":
                return NAO_INICIADA;
            case "Inativa":
                return INATIVA;
            case "Em Andamento":
                return EM_ANDAMENTO;
            case "Concluída":
            case "Concluida":
                return CONCLUIDA;
            default:
                // Tenta converter pelo nome do enum como fallback
                try {
                    return StatusTurma.valueOf(value);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Unknown status: " + value);
                }
        }
    }
}
