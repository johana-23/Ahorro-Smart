package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarioAhorroServiceTests {
    private final CalendarioAhorroService servicio = new CalendarioAhorroService();
    private BigDecimal dinero(String valor) { return new BigDecimal(valor); }
    private LocalDate fecha(String valor) { return LocalDate.parse(valor); }

    @Test void semanalIncluyeUltimoPeriodoIncompleto() {
        var r = servicio.calcular(dinero("100.00"), fecha("2027-01-01"), fecha("2027-01-18"), Frecuencia.semanal, null);
        assertEquals(3, r.periodosDisponibles());
        assertEquals(fecha("2027-01-08"), r.cuotas().get(0).fecha());
        assertEquals(fecha("2027-01-15"), r.cuotas().get(1).fecha());
        assertEquals(fecha("2027-01-18"), r.cuotas().get(2).fecha());
        assertEquals(dinero("33.34"), r.aporteRequerido());
        assertEquals(dinero("33.32"), r.cuotas().get(2).montoEsperado());
        assertEquals(dinero("100.00"), r.totalProgramado());
        assertTrue(r.cubreObjetivo());
    }

    @Test void quincenalEsCadaQuinceDias() {
        var r = servicio.calcular(dinero("300.00"), fecha("2027-01-31"), fecha("2027-03-02"), Frecuencia.quincenal, null);
        assertEquals(2, r.periodosDisponibles());
        assertEquals(fecha("2027-02-15"), r.cuotas().get(0).fecha());
        assertEquals(fecha("2027-03-02"), r.cuotas().get(1).fecha());
        assertEquals(dinero("150.00"), r.aporteRequerido());
    }

    @Test void mensualConservaDiaOriginalEnAnioBisiesto() {
        var r = servicio.calcular(dinero("300.00"), fecha("2028-01-31"), fecha("2028-04-30"), Frecuencia.mensual, null);
        assertEquals(3, r.periodosDisponibles());
        assertEquals(fecha("2028-02-29"), r.cuotas().get(0).fecha());
        assertEquals(fecha("2028-03-31"), r.cuotas().get(1).fecha());
        assertEquals(fecha("2028-04-30"), r.cuotas().get(2).fecha());
    }

    @Test void aporteElegidoInsuficienteExponeFaltante() {
        var r = servicio.calcular(dinero("100.00"), fecha("2027-01-01"), fecha("2027-01-15"), Frecuencia.semanal, dinero("30.00"));
        assertEquals(dinero("50.00"), r.aporteRequerido());
        assertEquals(dinero("60.00"), r.totalProgramado());
        assertEquals(dinero("40.00"), r.faltanteAlVencimiento());
        assertFalse(r.cubreObjetivo());
    }

    @Test void aporteElegidoAltoNoGeneraExcedenteNiCuotasCero() {
        var r = servicio.calcular(dinero("100.00"), fecha("2027-01-01"), fecha("2027-02-01"), Frecuencia.semanal, dinero("70.00"));
        assertEquals(5, r.periodosDisponibles());
        assertEquals(2, r.cuotas().size());
        assertEquals(dinero("30.00"), r.cuotas().get(1).montoEsperado());
        assertTrue(r.cubreObjetivo());
    }

    @Test void saldoCeroYPlazoQueVenceHoy() {
        var hoy = fecha("2027-01-01");
        var cero = servicio.calcular(dinero("0"), hoy, hoy, Frecuencia.mensual, null);
        assertTrue(cero.cuotas().isEmpty());
        assertTrue(cero.cubreObjetivo());
        var ultimo = servicio.calcular(dinero("0.01"), hoy, hoy, Frecuencia.mensual, null);
        assertEquals(1, ultimo.periodosDisponibles());
        assertEquals(hoy, ultimo.cuotas().get(0).fecha());
        assertEquals(dinero("0.01"), ultimo.aporteRequerido());
    }

    @Test void rechazaDatosInvalidos() {
        var hoy = fecha("2027-01-01");
        assertThrows(MovimientoException.class, () -> servicio.calcular(dinero("-1"), hoy, hoy, Frecuencia.semanal, null));
        assertThrows(MovimientoException.class, () -> servicio.calcular(dinero("1.001"), hoy, hoy, Frecuencia.semanal, null));
        assertThrows(MovimientoException.class, () -> servicio.calcular(dinero("1"), hoy, hoy.minusDays(1), Frecuencia.semanal, null));
        assertThrows(MovimientoException.class, () -> servicio.calcular(dinero("1"), hoy, hoy, Frecuencia.semanal, dinero("0")));
        assertThrows(MovimientoException.class, () -> servicio.calcular(dinero("1"), hoy, hoy, null, null));
        assertThrows(MovimientoException.class, () -> servicio.calcular(dinero("10000000000"), hoy, hoy, Frecuencia.semanal, null));
    }
}
