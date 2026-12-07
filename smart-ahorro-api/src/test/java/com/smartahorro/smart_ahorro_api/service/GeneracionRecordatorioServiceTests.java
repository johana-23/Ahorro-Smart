package com.smartahorro.smart_ahorro_api.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeneracionRecordatorioServiceTests {
    private final LocalTime hora = LocalTime.of(9, 0);
    private GeneracionRecordatorioService.Periodo periodo(String frecuencia, String ahora) {
        return GeneracionRecordatorioService.ultimoVencimiento(frecuencia, hora, LocalDateTime.parse(ahora));
    }
    @Test void diariaAntesEnYDespuesDeLaHora() {
        assertEquals(LocalDate.parse("2026-12-06"), periodo("diaria", "2026-12-07T08:59:59").inicio());
        assertEquals(LocalDateTime.parse("2026-12-07T09:00"), periodo("diaria", "2026-12-07T09:00").programado());
        assertEquals(LocalDate.parse("2026-12-07"), periodo("diaria", "2026-12-07T23:59").inicio());
    }
    @Test void semanalLunesYCambioDeAnio() {
        assertEquals(LocalDate.parse("2026-11-30"), periodo("semanal", "2026-12-07T08:59").inicio());
        assertEquals(LocalDate.parse("2026-12-07"), periodo("semanal", "2026-12-07T09:00").inicio());
        assertEquals(LocalDate.parse("2026-12-28"), periodo("semanal", "2027-01-03T23:59").inicio());
    }
    @Test void mensualPrimerDiaYFebreroBisiesto() {
        assertEquals(LocalDate.parse("2027-12-01"), periodo("mensual", "2028-01-01T08:59").inicio());
        assertEquals(LocalDate.parse("2028-02-01"), periodo("mensual", "2028-02-29T23:59").inicio());
        assertEquals(LocalDate.parse("2028-03-01"), periodo("mensual", "2028-03-01T09:00").inicio());
    }
    @Test void recuperarSoloUltimoYNoDuplicarPorCambioDeHora() {
        var p = periodo("semanal", "2026-12-13T18:00");
        assertEquals(LocalDate.parse("2026-12-07"), p.inicio());
        assertTrue(p.pendiente(null));
        assertTrue(p.pendiente(LocalDateTime.parse("2026-10-01T09:00")));
        assertFalse(p.pendiente(LocalDateTime.parse("2026-12-07T08:00")));
        assertFalse(p.pendiente(LocalDateTime.parse("2026-12-13T17:59")));
    }
}
