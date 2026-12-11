package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Indicadores de un único período; el contexto actual se etiqueta en el resumen. */
public record ReporteResponse(AnalisisFinancieroResponse resumen,
        List<Mes> meses, List<Categoria> categorias, ReporteAhorroResponse ahorro, FiltroHistorial filtros, OpcionesConsultaFinanciera opciones) {
    public ReporteResponse {
        meses = List.copyOf(meses);
        categorias = List.copyOf(categorias);
    }

    /** mes: yyyy-MM; inicio y fin corresponden al tramo realmente consultado. */
    public record Mes(String mes, LocalDate inicio, LocalDate fin, LocalDateTime corte,
            boolean parcial, BigDecimal ingresos, BigDecimal gastos, BigDecimal balance,
            long cantidadIngresos, long cantidadGastos) {}

    public record Categoria(Long categoriaId, String nombre, BigDecimal monto,
            long cantidad, BigDecimal porcentaje, BigDecimal gastosFijos, BigDecimal gastosVariables) {}
}
