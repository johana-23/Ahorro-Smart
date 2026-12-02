package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

/** Reglas puras de consulta financiera, sin dependencias de persistencia. */
public final class ReglasDashboard {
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
        if (edad.compareTo(Duration.ofHours(48)) < 0) return "floreciendo";
        if (edad.compareTo(Duration.ofHours(72)) < 0) return "marchitandose";
        return "necesita_agua";
    }
}
