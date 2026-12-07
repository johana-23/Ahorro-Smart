package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

/** Reglas puras de consulta financiera, sin dependencias de persistencia. */
public final class ReglasDashboard {
    private static final Duration LIMITE_FLORECIENDO = Duration.ofHours(48);
    private static final Duration LIMITE_MARCHITANDOSE = Duration.ofHours(72);
    private ReglasDashboard() {}
    public static BigDecimal saldo(BigDecimal inicial, BigDecimal ingresos, BigDecimal gastos, BigDecimal efectoAportes) {
        return inicial == null ? null : inicial.add(ingresos).subtract(gastos).add(efectoAportes).setScale(2, RoundingMode.UNNECESSARY);
    }
    public static String color(BigDecimal reserva, BigDecimal gastoTotal, int meses) {
        if (reserva == null || meses <= 0 || gastoTotal == null || gastoTotal.signum() <= 0) return "indeterminado";
        BigDecimal cobertura = reserva.multiply(BigDecimal.valueOf(meses));
        if (cobertura.compareTo(gastoTotal.multiply(BigDecimal.valueOf(3))) >= 0) return "verde";
        return cobertura.compareTo(gastoTotal) >= 0 ? "amarillo" : "rojo";
    }
    public static String planta(boolean metasActivas, LocalDateTime ultimo, LocalDateTime ahora) {
        if (!metasActivas) return "sin_metas";
        if (ultimo == null || ultimo.isAfter(ahora)) return "sin_aportes";
        Duration edad = Duration.between(ultimo, ahora);
        if (edad.compareTo(LIMITE_FLORECIENDO) < 0) return "floreciendo";
        if (edad.compareTo(LIMITE_MARCHITANDOSE) < 0) return "marchitandose";
        return "necesita_agua";
    }
    /** El siguiente cambio temporal, si no intervienen nuevos movimientos ni cambios de meta. */
    public static LocalDateTime proximoCambioPlanta(boolean metasActivas, LocalDateTime ultimo, LocalDateTime ahora) {
        return switch (planta(metasActivas, ultimo, ahora)) {
            case "floreciendo" -> ultimo.plus(LIMITE_FLORECIENDO);
            case "marchitandose" -> ultimo.plus(LIMITE_MARCHITANDOSE);
            default -> null;
        };
    }
}
