package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Resumen de movimientos registrados y contexto financiero actual, no saldo histórico. */
public record AnalisisFinancieroResponse(
        long usuarioId, String moneda, String zonaHoraria,
        LocalDate inicio, LocalDate fin, LocalDateTime cortePeriodo,
        boolean incluyeDiaEnCurso, BigDecimal ingresos, BigDecimal gastos,
        BigDecimal balance, long cantidadIngresos, long cantidadGastos,
        BigDecimal gastosFijos, BigDecimal gastosVariables,
        BigDecimal porcentajeVariable, BigDecimal gastosSinClasificar,
        long cantidadGastosSinClasificar, long movimientosSinHora,
        EstadoDatos estadoDatos, ContextoActual contextoActual) {
    public enum EstadoDatos { SIN_MOVIMIENTOS, SOLO_INGRESOS, SOLO_GASTOS, CON_MOVIMIENTOS }
    public record ContextoActual(LocalDateTime consultadoEn,
            CapacidadAhorroResponse capacidadAhorro,
            BigDecimal saldoDisponible, LocalDate fechaReferenciaSaldo) {}
}
