package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Reglas puras de progreso y cumplimiento de metas (sin Spring ni base de datos). */
public final class ReglasProgreso {

    /** Hitos intermedios de progreso, en porcentaje. El 100 % es "meta alcanzada". */
    public static final List<Integer> HITOS = List.of(25, 50, 75);

    private ReglasProgreso() {
    }

    public static boolean metaAlcanzada(BigDecimal actual, BigDecimal objetivo) {
        return objetivo != null
                && objetivo.signum() > 0
                && actual != null
                && actual.compareTo(objetivo) >= 0;
    }

    /**
     * Mayor hito (25, 50 o 75) ya alcanzado, o null. Si un aporte salta varios hitos,
     * solo se devuelve el mayor. Compara montos exactos para evitar errores de redondeo.
     */
    public static Integer hitoAlcanzado(BigDecimal actual, BigDecimal objetivo) {
        if (actual == null || objetivo == null || objetivo.signum() <= 0 || metaAlcanzada(actual, objetivo)) {
            return null;
        }
        Integer alcanzado = null;
        for (int hito : HITOS) {
            // actual * 100 >= hito * objetivo
            if (actual.multiply(BigDecimal.valueOf(100))
                    .compareTo(objetivo.multiply(BigDecimal.valueOf(hito))) >= 0) {
                alcanzado = hito;
            }
        }
        return alcanzado;
    }

    public static long diasEmpleados(LocalDate inicio, LocalDate fin) {
        if (inicio == null || fin == null) {
            return 0;
        }
        return Math.max(0, ChronoUnit.DAYS.between(inicio, fin));
    }

    /** A_TIEMPO, CON_RETRASO o SIN_FECHA_LIMITE. */
    public static String estadoCumplimiento(LocalDate fechaLimite, LocalDate fechaCompletada) {
        if (fechaLimite == null) {
            return "SIN_FECHA_LIMITE";
        }
        return fechaCompletada.isAfter(fechaLimite) ? "CON_RETRASO" : "A_TIEMPO";
    }
}
