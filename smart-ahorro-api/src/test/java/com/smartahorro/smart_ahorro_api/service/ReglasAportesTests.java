package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository.SaldoInicial;
import com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService.Estado;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReglasAportesTests {
    private final LocalDateTime ahora = LocalDateTime.parse("2026-12-06T19:00:00.000001");
    private final LocalDateTime corte = ahora.minusNanos(1000);
    private BigDecimal d(String s) { return new BigDecimal(s); }
    private MetaAhorro meta(String actual) { return new MetaAhorro(1L, "Viaje", d("1000.00"), d(actual), ahora.toLocalDate(), 6); }
    private Estado estado(LocalDateTime hora, BigDecimal saldo) { return new Estado(new SaldoInicial(d("800.00"), ahora.toLocalDate(), hora), saldo, ahora); }
    private void signos(String tipo, String origen, String inicial, String neto, String disponible) {
        var r = ReglasAportes.efectos(tipo, origen, d("100.00"));
        assertEquals(d(inicial), r.inicial());
        assertEquals(d(neto), r.nuevosNetos());
        assertEquals(d(disponible), r.disponiblePotencial());
        assertEquals(d(inicial).add(d(neto)), r.reserva());
    }
    @Test void inicialYCorreccionesNoAfectanDisponible() {
        signos("saldo_inicial", null, "100.00", "0.00", "0.00");
        signos("ajuste_inicial_aumento", null, "100.00", "0.00", "0.00");
        signos("ajuste_inicial_disminucion", null, "-100.00", "0.00", "0.00");
    }
    @Test void transferenciasYReversionesTienenSignosOpuestos() {
        signos("normal", null, "0.00", "100.00", "-100.00");
        signos("devolucion", null, "0.00", "-100.00", "100.00");
        signos("compensacion_devolucion", "devolucion", "0.00", "100.00", "-100.00");
        signos("reversion_aporte", "normal", "0.00", "-100.00", "100.00");
        signos("reversion_aporte", "devolucion", "0.00", "100.00", "-100.00");
        signos("reversion_aporte", "compensacion_devolucion", "0.00", "-100.00", "100.00");
        assertThrows(MovimientoException.class, () -> ReglasAportes.efectos("reversion_aporte", "saldo_inicial", d("100")));
        assertThrows(MovimientoException.class, () -> ReglasAportes.efectos("reversion_aporte", null, d("100")));
    }
    @Test void aporteNuevoTransfiereSinCambiarLaSumaDeFondos() {
        var r = ReglasAportes.validarNuevo(meta("200.00"), estado(corte, d("800.00")), d("300.00"));
        assertEquals(d("500.00"), r.reservaPosterior());
        assertEquals(d("500.00"), r.disponiblePosterior());
        assertEquals(d("1000.00"), r.reservaPosterior().add(r.disponiblePosterior()));
    }
    @Test void respetaCorteExactoYNoAceptaFechaFutura() {
        var e = estado(corte, d("800.00"));
        var efectos = ReglasAportes.efectos("normal", null, d("100.00"));
        assertEquals(0, ReglasAportes.efectoDisponible(e, efectos, corte.minusNanos(1000)).signum());
        assertEquals(0, ReglasAportes.efectoDisponible(e, efectos, corte).signum());
        assertEquals(d("-100.00"), ReglasAportes.efectoDisponible(e, efectos, ahora));
        assertEquals(0, ReglasAportes.efectoDisponible(e, efectos, ahora.plusNanos(1000)).signum());
        assertEquals("APORTE_FUERA_CORTE", assertThrows(MovimientoException.class, () -> ReglasAportes.validarNuevo(meta("200.00"), estado(ahora,d("800.00")), d("100"))).codigo());
    }
    @Test void corteHistoricoSoloDesdeDiaSiguiente() {
        var e = estado(null, d("800.00"));
        assertEquals("APORTE_FUERA_CORTE", assertThrows(MovimientoException.class, () -> ReglasAportes.validarNuevo(meta("200.00"), e, d("100"))).codigo());
        var posterior = new Estado(e.inicial(), e.saldo(), ahora.plusDays(1));
        assertEquals(d("700.00"), ReglasAportes.validarNuevo(meta("200.00"), posterior, d("100")).disponiblePosterior());
    }
    @Test void rechazaSaldoDesconocidoOInsuficiente() {
        assertEquals("SALDO_NO_CONFIGURADO", assertThrows(MovimientoException.class, () -> ReglasAportes.validarNuevo(meta("200.00"), new Estado(null, null, ahora), d("100"))).codigo());
        assertEquals("SALDO_NO_CALCULABLE", assertThrows(MovimientoException.class, () -> ReglasAportes.validarNuevo(meta("200.00"), estado(corte,null), d("100"))).codigo());
        for (var saldo : new String[]{"99.99", "0.00", "-1.00"}) {
            assertEquals("SALDO_INSUFICIENTE", assertThrows(MovimientoException.class, () -> ReglasAportes.validarNuevo(meta("200.00"), estado(corte,d(saldo)), d("100"))).codigo());
        }
    }
    @Test void noSuperaObjetivoYNoAportaAMetaCumplida() {
        var e = estado(corte,d("800.00"));
        assertEquals(d("1000.00"), ReglasAportes.validarNuevo(meta("200.00"),e,d("800")).reservaPosterior());
        assertEquals("APORTE_SUPERA_OBJETIVO", assertThrows(MovimientoException.class, () -> ReglasAportes.validarNuevo(meta("200.00"),e,d("800.01"))).codigo());
        assertEquals("META_NO_ACTIVA", assertThrows(MovimientoException.class, () -> ReglasAportes.validarNuevo(meta("1000.00"),e,d("1"))).codigo());
    }
    @Test void validaPrecisionYLimitesMonetarios() {
        for (var monto : new String[]{"0", "-1", "0.001", "10000000000"}) {
            assertThrows(MovimientoException.class, () -> ReglasAportes.montoPositivo(d(monto)));
        }
        assertEquals(d("9999999999.99"), ReglasAportes.montoPositivo(d("9999999999.99")));
    }
}
