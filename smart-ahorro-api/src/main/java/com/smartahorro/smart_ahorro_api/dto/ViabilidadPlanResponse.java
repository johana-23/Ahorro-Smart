package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Calendario;
import java.math.BigDecimal;
import java.util.List;

/** Propuesta temporal. No confirma un plan ni representa dinero disponible. */
public record ViabilidadPlanResponse(long metaId, CapacidadAhorroResponse capacidad,
        BigDecimal compromisosVencidosOtrosPlanes, BigDecimal aporteSugerido,
        Calendario requerido, Calendario elegido, Calendario sugerido,
        Estado viabilidadRequerido, Estado viabilidadElegido, List<Mes> meses) {
    public enum Estado { INCOMPLETA, VIABLE, NO_VIABLE }
    public record Mes(String periodo, BigDecimal otrosPlanes, BigDecimal capacidadRestante,
            BigDecimal aporteRequerido, BigDecimal aporteElegido, BigDecimal aporteSugerido) {}
    public ViabilidadPlanResponse { meses = List.copyOf(meses); }
}
