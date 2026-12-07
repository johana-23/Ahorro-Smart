package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Movimientos del período y estado vigente, no una reconstrucción histórica de metas. */
public record ReporteAhorroResponse(LocalDate inicio, LocalDate fin, LocalDateTime cortePeriodo,
        LocalDateTime consultadoEn, ReservaActual reservaActual, Movimientos movimientosPeriodo,
        List<Meta> metas, List<Plan> planes) {
    public ReporteAhorroResponse {
        metas = List.copyOf(metas);
        planes = List.copyOf(planes);
    }
    public record ReservaActual(BigDecimal total, BigDecimal enMetasCanceladas,
            long metasEnProgreso, long metasCumplidas, long metasCanceladas) {}
    public record TipoMovimiento(String tipo, long cantidad, BigDecimal montoBruto) {}
    /** Los netos son variaciones registradas en el período, no saldo disponible. */
    public record Movimientos(long cantidad, BigDecimal aportesNuevosBrutos,
            BigDecimal devolucionesBrutas, BigDecimal transferenciasNetas,
            BigDecimal variacionReservaDeclarada, long registrosInconsistentes,
            List<TipoMovimiento> tipos) {
        public Movimientos { tipos = List.copyOf(tipos); }
    }
    public record Meta(long id, String nombre, String estadoActual, LocalDate fechaInicio,
            LocalDate fechaLimiteActual, BigDecimal objetivoActual, BigDecimal reservaActual,
            BigDecimal progresoActual, BigDecimal faltanteObjetivoActual, Movimientos movimientosPeriodo) {}
    /** Selección por fecha programada; crédito y pendiente evaluados al instante de consulta.
     * En versiones inactivas el pendiente no constituye un compromiso exigible. */
    public record CuotasPeriodo(long cantidad, BigDecimal montoProgramado,
            BigDecimal creditoActual, BigDecimal pendienteActual,
            long cantidadVencidasActivas, BigDecimal pendienteVencidoActivo) {}
    public record Plan(long id, long metaId, String estadoActual, LocalDate fechaInicio,
            LocalDate fechaFinPlanificada, String frecuencia, BigDecimal montoPeriodico,
            CuotasPeriodo cuotasPeriodo) {}
}
