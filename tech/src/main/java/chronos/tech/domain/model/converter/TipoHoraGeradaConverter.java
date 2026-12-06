package chronos.tech.domain.model.converter;

import chronos.tech.domain.model.enums.TipoHoraGerada;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.text.Normalizer;
import java.util.Locale;

@Converter
public class TipoHoraGeradaConverter implements AttributeConverter<TipoHoraGerada, String> {

    @Override
    public String convertToDatabaseColumn(TipoHoraGerada value) {
        if (value == null) return null;
        return switch (value) {
            case FORMACAO -> "Formacao";
            case VOLUNTARIADO -> "Voluntariado";
            case CULTURA -> "Cultura";
        };
    }

    @Override
    public TipoHoraGerada convertToEntityAttribute(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = Normalizer.normalize(value.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT);
        return TipoHoraGerada.valueOf(normalized);
    }
}
