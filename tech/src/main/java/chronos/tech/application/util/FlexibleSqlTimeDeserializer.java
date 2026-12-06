package chronos.tech.application.util;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.sql.Time;
import java.time.LocalTime;

public class FlexibleSqlTimeDeserializer extends ValueDeserializer<Time> {
    @Override
    public Time deserialize(JsonParser parser, DeserializationContext context) {
        String value = parser.getString();
        if (value == null || value.isBlank()) return null;
        try {
            return Time.valueOf(LocalTime.parse(value.trim(), java.time.format.DateTimeFormatter.ofPattern("HH:mm[:ss]")));
        } catch (RuntimeException e) {
            throw context.weirdStringException(value, Time.class, "Use o formato HH:mm ou HH:mm:ss");
        }
    }
}
