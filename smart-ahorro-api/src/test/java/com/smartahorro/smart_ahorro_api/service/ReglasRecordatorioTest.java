package com.smartahorro.smart_ahorro_api.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ReglasRecordatorioTest {

    private static final LocalDateTime LUNES_9 = LocalDateTime.of(2026, 12, 7, 9, 15); // lunes 7-dic-2026

    @Test void inactivoNuncaRecuerda() {
        assertFalse(ReglasRecordatorio.corresponde(false, "DIARIA", 1, 1, 9, LUNES_9));
    }

    @Test void respetaLaHoraConfigurada() {
        assertTrue(ReglasRecordatorio.corresponde(true, "DIARIA", 1, 1, 9, LUNES_9));
        assertFalse(ReglasRecordatorio.corresponde(true, "DIARIA", 1, 1, 18, LUNES_9));
    }

    @Test void semanalRespetaElDia() {
        assertTrue(ReglasRecordatorio.corresponde(true, "SEMANAL", 1, 1, 9, LUNES_9));
        assertFalse(ReglasRecordatorio.corresponde(true, "SEMANAL", 2, 1, 9, LUNES_9));
    }

    @Test void mensualRespetaElDiaDelMes() {
        assertTrue(ReglasRecordatorio.corresponde(true, "MENSUAL", 1, 7, 9, LUNES_9));
        assertFalse(ReglasRecordatorio.corresponde(true, "MENSUAL", 1, 8, 9, LUNES_9));
    }

    @Test void frecuenciaDesconocidaNoRecuerda() {
        assertFalse(ReglasRecordatorio.corresponde(true, "CADA_MINUTO", 1, 1, 9, LUNES_9));
    }

    @Test void elMismoPeriodoTieneLaMismaClave() {
        LocalDateTime masTarde = LUNES_9.plusMinutes(30);
        assertEquals(ReglasRecordatorio.periodo("SEMANAL", LUNES_9), ReglasRecordatorio.periodo("SEMANAL", masTarde));
        assertEquals("2026-12-07", ReglasRecordatorio.periodo("DIARIA", LUNES_9));
        assertEquals("2026-12", ReglasRecordatorio.periodo("MENSUAL", LUNES_9));
        assertNotEquals(ReglasRecordatorio.periodo("SEMANAL", LUNES_9),
                ReglasRecordatorio.periodo("SEMANAL", LUNES_9.plusWeeks(1)));
    }
}
