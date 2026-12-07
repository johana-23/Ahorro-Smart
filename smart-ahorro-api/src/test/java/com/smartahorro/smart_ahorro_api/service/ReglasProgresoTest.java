package com.smartahorro.smart_ahorro_api.service;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReglasProgresoTest {

    private static BigDecimal d(String v) { return new BigDecimal(v); }

    @Test void hitosSegunProgreso() {
        assertNull(ReglasProgreso.hitoAlcanzado(d("249.99"), d("1000")));
        assertEquals(25, ReglasProgreso.hitoAlcanzado(d("250"), d("1000")));
        assertEquals(50, ReglasProgreso.hitoAlcanzado(d("500"), d("1000")));
        assertEquals(75, ReglasProgreso.hitoAlcanzado(d("999.99"), d("1000"))); // un aporte que salta hitos: el mayor
        assertNull(ReglasProgreso.hitoAlcanzado(d("1000"), d("1000")));          // 100 % es meta alcanzada
        assertNull(ReglasProgreso.hitoAlcanzado(d("10"), d("0")));
    }

    @Test void metaAlcanzada() {
        assertFalse(ReglasProgreso.metaAlcanzada(d("999.99"), d("1000")));
        assertTrue(ReglasProgreso.metaAlcanzada(d("1000"), d("1000")));
        assertTrue(ReglasProgreso.metaAlcanzada(d("1200"), d("1000")));
        assertFalse(ReglasProgreso.metaAlcanzada(d("0"), d("0")));
        assertFalse(ReglasProgreso.metaAlcanzada(null, d("1000")));
    }

    @Test void tiempoYCumplimiento() {
        LocalDate ini = LocalDate.of(2026, 1, 1);
        assertEquals(60, ReglasProgreso.diasEmpleados(ini, LocalDate.of(2026, 3, 2)));
        assertEquals(0, ReglasProgreso.diasEmpleados(null, LocalDate.of(2026, 3, 2)));
        LocalDate fin = LocalDate.of(2026, 3, 2);
        assertEquals("A_TIEMPO", ReglasProgreso.estadoCumplimiento(fin, fin));
        assertEquals("CON_RETRASO", ReglasProgreso.estadoCumplimiento(fin.minusDays(1), fin));
        assertEquals("SIN_FECHA_LIMITE", ReglasProgreso.estadoCumplimiento(null, fin));
    }
}
