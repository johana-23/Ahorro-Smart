package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Escenario matemático, no confirmación ni garantía de cumplimiento. */
public record ProyeccionMetaResponse(LocalDate fechaBase, LocalDate fechaLimite,
        BigDecimal montoObjetivo, BigDecimal montoReservado, BigDecimal montoPendiente,
        Frecuencia frecuencia, BigDecimal aportePeriodico, Long aportesNecesarios,
        LocalDate fechaEstimada, Long diasEstimados, BigDecimal programadoAlVencimiento,
        BigDecimal faltanteAlVencimiento, Boolean cubreObjetivoAlVencimiento,
        Estado estado, List<String> supuestos) {
    public enum Estado { OBJETIVO_CUBIERTO, SIN_APORTE, EN_PLAZO, FUERA_DE_PLAZO, FECHA_FUERA_RANGO }
    public ProyeccionMetaResponse { supuestos = List.copyOf(supuestos); }
}
