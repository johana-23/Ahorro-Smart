package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Indicadores de movimientos registrados; no representan necesariamente todo el consumo real. */
public record PatronesConsumoResponse(AnalisisFinancieroResponse resumen, long diasPeriodo,
        List<Categoria> categorias, Comparacion comparacion, List<Oportunidad> oportunidades) {
    public PatronesConsumoResponse {
        categorias = List.copyOf(categorias);
        oportunidades = List.copyOf(oportunidades);
    }

    public record Categoria(Long categoriaId, String nombre, BigDecimal total, long cantidad,
            BigDecimal fijos, BigDecimal variables, long diasConGastos, long diasConGastosVariables,
            BigDecimal promedioPorRegistro, BigDecimal porcentajeGastos,
            BigDecimal totalAnterior, BigDecimal variacionMonto, BigDecimal variacionPorcentaje) {}

    /** Ventana inmediatamente anterior, de igual duración y hora de corte. */
    public record Comparacion(LocalDate inicio, LocalDate fin, LocalDateTime cortePeriodo,
            long cantidadIngresos, long cantidadGastos, long movimientosSinHora,
            AnalisisFinancieroResponse.EstadoDatos estadoDatos,
            BigDecimal ingresos, BigDecimal gastos, BigDecimal balance,
            BigDecimal variacionIngresos, BigDecimal variacionGastos, BigDecimal variacionBalance,
            BigDecimal porcentajeVariacionIngresos, BigDecimal porcentajeVariacionGastos) {}

    public enum TipoOportunidad { MAYOR_CONCENTRACION, VARIABLE_REPETIDO, AUMENTO_CATEGORIA, SIN_CLASIFICAR }

    /** Evidencia estructurada para T03; no afirma que un gasto sea innecesario. */
    public record Oportunidad(TipoOportunidad tipo, Categoria evidencia) {}
}
