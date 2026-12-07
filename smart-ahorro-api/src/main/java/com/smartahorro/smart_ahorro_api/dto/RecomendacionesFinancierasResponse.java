package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Orientación determinista basada en indicadores registrados, no una respuesta de IA. */
public record RecomendacionesFinancierasResponse(
        Fuente fuente, String moneda, LocalDate inicio, LocalDate fin, LocalDateTime cortePeriodo,
        List<String> advertencias, List<Recomendacion> recomendaciones) {
    public RecomendacionesFinancierasResponse {
        advertencias = List.copyOf(advertencias);
        recomendaciones = List.copyOf(recomendaciones);
    }

    public enum Fuente { REGLAS_INTERNAS }
    public enum Prioridad { ALTA, MEDIA, INFORMATIVA }
    public enum Codigo {
        COMPLETAR_REGISTROS, COMPLETAR_PERFIL, CONFIGURAR_SALDO,
        REVISAR_DEFICIT_REGISTRADO, REVISAR_BALANCE_CERO, EVALUAR_EXCEDENTE_REGISTRADO,
        REVISAR_CAPACIDAD_NEGATIVA, REVISAR_CAPACIDAD_CERO, REVISAR_SALDO_NEGATIVO,
        REVISAR_CONCENTRACION, REVISAR_VARIABLE_REPETIDO, REVISAR_AUMENTO_CATEGORIA,
        CLASIFICAR_GASTOS
    }

    public record Evidencia(String indicador, BigDecimal valor, String unidad) {}
    public record Recomendacion(Codigo codigo, Prioridad prioridad, String titulo,
            String accion, String explicacion, Long categoriaId, List<Evidencia> evidencias) {
        public Recomendacion {
            evidencias = List.copyOf(evidencias);
        }
    }
}
