package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.ProyeccionMetaResponse.Estado;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProyeccionAhorroServiceTests {
    private final ProyeccionAhorroService servicio = new ProyeccionAhorroService(new CalendarioAhorroService());
    private BigDecimal dinero(String s) { return new BigDecimal(s); }
    private LocalDate fecha(String s) { return LocalDate.parse(s); }

    @Test void calculaPendienteSinContarDosVecesLaReserva() {
        var p = servicio.proyectar(dinero("1000"), dinero("400"), fecha("2027-01-01"),
                fecha("2027-06-01"), Frecuencia.mensual, dinero("200"));
        assertEquals(dinero("600.00"), p.montoPendiente());
        assertEquals(3L, p.aportesNecesarios());
        assertEquals(fecha("2027-04-01"), p.fechaEstimada());
        assertEquals(90L, p.diasEstimados());
        assertEquals(dinero("600.00"), p.programadoAlVencimiento());
        assertEquals(Estado.EN_PLAZO, p.estado());
        assertTrue(p.cubreObjetivoAlVencimiento());
    }

    @Test void respetaUltimoVencimientoRecortadoYCentavos() {
        var p = servicio.proyectar(dinero("100"), dinero("0"), fecha("2027-01-01"),
                fecha("2027-01-18"), Frecuencia.semanal, dinero("33.34"));
        assertEquals(fecha("2027-01-18"), p.fechaEstimada());
        assertEquals(dinero("100.00"), p.programadoAlVencimiento());
        assertEquals(dinero("0.00"), p.faltanteAlVencimiento());
        assertEquals(3L, p.aportesNecesarios());
    }

    @Test void faltanteContinuaHipoteticamenteDespuesDelPlazo() {
        var p = servicio.proyectar(dinero("100"), dinero("0"), fecha("2027-01-01"),
                fecha("2027-01-18"), Frecuencia.semanal, dinero("20"));
        assertEquals(dinero("60.00"), p.programadoAlVencimiento());
        assertEquals(dinero("40.00"), p.faltanteAlVencimiento());
        assertEquals(fecha("2027-02-01"), p.fechaEstimada());
        assertEquals(5L, p.aportesNecesarios());
        assertEquals(Estado.FUERA_DE_PLAZO, p.estado());
        assertFalse(p.cubreObjetivoAlVencimiento());
    }

    @Test void conservaAnclajeMensualYQuincenalDeQuinceDias() {
        var mensual = servicio.proyectar(dinero("300"), dinero("0"), fecha("2028-01-31"),
                fecha("2028-05-31"), Frecuencia.mensual, dinero("100"));
        assertEquals(fecha("2028-04-30"), mensual.fechaEstimada());
        var quincenal = servicio.proyectar(dinero("200"), dinero("0"), fecha("2027-01-31"),
                fecha("2027-04-30"), Frecuencia.quincenal, dinero("100"));
        assertEquals(fecha("2027-03-02"), quincenal.fechaEstimada());
    }

    @Test void plazoVencidoNoInventaResultadoHistorico() {
        var p = servicio.proyectar(dinero("300"), dinero("100"), fecha("2027-02-01"),
                fecha("2027-01-31"), Frecuencia.mensual, dinero("100"));
        assertNull(p.programadoAlVencimiento());
        assertNull(p.faltanteAlVencimiento());
        assertNull(p.cubreObjetivoAlVencimiento());
        assertEquals(fecha("2027-04-01"), p.fechaEstimada());
        assertEquals(Estado.FUERA_DE_PLAZO, p.estado());
    }

    @Test void distingueObjetivoCubiertoYFaltaDeAporte() {
        var base = fecha("2027-01-01");
        var limite = base.plusMonths(1);
        var cubierta = servicio.proyectar(dinero("100"), dinero("120"), base, limite, null, null);
        assertEquals(Estado.OBJETIVO_CUBIERTO, cubierta.estado());
        assertEquals(dinero("0.00"), cubierta.montoPendiente());
        assertEquals(0L, cubierta.aportesNecesarios());
        assertEquals(0L, cubierta.diasEstimados());
        var sinAporte = servicio.proyectar(dinero("100"), dinero("0"), base, limite, Frecuencia.mensual, dinero("0"));
        assertEquals(Estado.SIN_APORTE, sinAporte.estado());
        assertNull(sinAporte.fechaEstimada());
        assertNull(sinAporte.aportesNecesarios());
        assertEquals(dinero("100.00"), sinAporte.faltanteAlVencimiento());
        assertFalse(sinAporte.cubreObjetivoAlVencimiento());
    }

    @Test void fechaExtremaNoDesbordaNiMaterializaCuotas() {
        var p = servicio.proyectar(dinero("9999999999.99"), dinero("0"), fecha("2027-01-01"),
                fecha("2027-02-01"), Frecuencia.mensual, dinero("0.01"));
        assertEquals(999999999999L, p.aportesNecesarios());
        assertNull(p.fechaEstimada());
        assertEquals(Estado.FECHA_FUERA_RANGO, p.estado());
        assertEquals(dinero("9999999999.98"), p.faltanteAlVencimiento());
    }

    @Test void rechazaImportesYFechasInvalidos() {
        var base = fecha("2027-01-01");
        var limite = base.plusMonths(1);
        assertThrows(MovimientoException.class, () -> servicio.proyectar(dinero("0"), dinero("0"), base, limite, Frecuencia.semanal, dinero("1")));
        assertThrows(MovimientoException.class, () -> servicio.proyectar(dinero("1"), dinero("-1"), base, limite, Frecuencia.semanal, dinero("1")));
        assertThrows(MovimientoException.class, () -> servicio.proyectar(dinero("1"), dinero("0"), base, limite, Frecuencia.semanal, dinero("0.001")));
        assertThrows(MovimientoException.class, () -> servicio.proyectar(dinero("1"), dinero("0"), base, limite, null, dinero("1")));
        assertThrows(MovimientoException.class, () -> servicio.proyectar(dinero("1"), dinero("0"), base, base.plusMonths(121), Frecuencia.semanal, dinero("1")));
    }

    @Test void vencimientoHoyPermiteCuotaFinalHoy() {
        var hoy = fecha("2027-01-01");
        var p = servicio.proyectar(dinero("100"), dinero("0"), hoy, hoy, Frecuencia.mensual, dinero("100"));
        assertEquals(hoy, p.fechaEstimada());
        assertEquals(0L, p.diasEstimados());
        assertEquals(Estado.EN_PLAZO, p.estado());
    }
}
