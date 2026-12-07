package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.service.ViabilidadPlanService.EvaluacionDistribucion;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Comparación temporal; ninguna alternativa representa un plan confirmado. */
public record SimulacionMetaResponse(long usuarioId, long metaId, String estadoMeta,
        LocalDate fechaBase, LocalDate fechaInicio, LocalDate fechaLimite, BigDecimal montoObjetivo,
        BigDecimal montoReservado, BigDecimal montoPendiente, CapacidadAhorroResponse capacidad,
        PlanVigente planVigente, List<Alternativa> alternativas, List<String> supuestos) {
    public record PlanVigente(long planId, String frecuencia, BigDecimal montoAporte,
            BigDecimal pendienteCuotas, BigDecimal pendienteVencido,
            BigDecimal proyectadoCalendario, BigDecimal faltanteCalendario,
            LocalDate fechaEstimada, BigDecimal proyectadoAlVencimiento,
            BigDecimal faltanteAlVencimiento, EvaluacionDistribucion evaluacion) {}
    public record Alternativa(int numero, int plazoMeses, ProyeccionMetaResponse proyeccion,
            EvaluacionDistribucion evaluacion) {}
    public SimulacionMetaResponse {
        alternativas = List.copyOf(alternativas);
        supuestos = List.copyOf(supuestos);
    }
}
