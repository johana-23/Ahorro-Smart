package com.smartahorro.smart_ahorro_api.service;

import java.time.LocalDateTime;
import java.time.temporal.IsoFields;
import java.util.Set;

/** Reglas puras de programación de recordatorios (sin Spring ni base de datos). */
public final class ReglasRecordatorio {

    public static final Set<String> FRECUENCIAS = Set.of("DIARIA", "SEMANAL", "MENSUAL");

    private ReglasRecordatorio() {
    }

    /**
     * ¿Toca enviar el recordatorio a esta hora?
     * @param diaSemana 1 = lunes ... 7 = domingo
     * @param diaMes    1..28
     * @param hora      0..23
     */
    public static boolean corresponde(boolean activo, String frecuencia, int diaSemana, int diaMes,
                                      int hora, LocalDateTime ahora) {
        if (!activo || frecuencia == null || ahora.getHour() != hora) {
            return false;
        }
        return switch (frecuencia) {
            case "DIARIA" -> true;
            case "SEMANAL" -> ahora.getDayOfWeek().getValue() == diaSemana;
            case "MENSUAL" -> ahora.getDayOfMonth() == diaMes;
            default -> false;
        };
    }

    /** Identifica el periodo: dentro del mismo periodo el recordatorio se envía una sola vez. */
    public static String periodo(String frecuencia, LocalDateTime ahora) {
        return switch (frecuencia) {
            case "DIARIA" -> ahora.toLocalDate().toString();
            case "MENSUAL" -> String.format("%d-%02d", ahora.getYear(), ahora.getMonthValue());
            default -> String.format("%d-W%02d", ahora.get(IsoFields.WEEK_BASED_YEAR),
                    ahora.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
        };
    }
}
