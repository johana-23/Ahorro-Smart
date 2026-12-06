package com.smartahorro.smart_ahorro_api.entity;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** TIME(6) representa una hora civil, no un instante ni una duración. */
@Converter
public class HoraMovimientoConverter implements AttributeConverter<LocalTime, String> {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss.SSSSSS");
    public String convertToDatabaseColumn(LocalTime value) {
        return value == null ? null : FORMAT.format(value);
    }
    public LocalTime convertToEntityAttribute(String value) {
        return value == null ? null : LocalTime.parse(value);
    }
}
