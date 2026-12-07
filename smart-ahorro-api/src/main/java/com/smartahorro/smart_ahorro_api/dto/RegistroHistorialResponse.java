package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/** Registro existente, no un asiento contable nuevo. La identidad es fuente + id.
 * Los importes de planificación y ajustes se exponen aparte del monto de un movimiento.
 * Una hora nula significa que no se conoce; no representa medianoche.
 */
public record RegistroHistorialResponse(
        Fuente fuente, long id, String tipo, LocalDate fecha, LocalTime hora,
        BigDecimal monto, String descripcion, String origenIngreso,
        Long categoriaId, String categoria, String tipoGasto,
        Long metaId, String metaNombre, Long aporteOrigenId, String tipoAporteOrigen,
        Long cuotaId, String motivo, BigDecimal montoAnterior, BigDecimal montoNuevo,
        Long usuarioResponsableId, BigDecimal montoPeriodico, String frecuencia,
        String estadoPlanActual, LocalDate fechaFinPlan) {
    public enum Fuente { INGRESO, GASTO, APORTE, PLAN, SALDO_INICIAL, AJUSTE_SALDO_INICIAL }
}
