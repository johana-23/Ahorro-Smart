package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Contrato mínimo del proveedor externo. No incluye identificadores, credenciales ni texto libre. */
public record ResumenFinancieroIa(String moneda, LocalDate inicio, LocalDate fin,
        LocalDateTime cortePeriodo, boolean incluyeDiaEnCurso, long diasPeriodo,
        AnalisisFinancieroResponse.EstadoDatos estadoDatos, long cantidadIngresos,
        long cantidadGastos, long movimientosSinHora, BigDecimal ingresos, BigDecimal gastos,
        BigDecimal balance, BigDecimal gastosFijos, BigDecimal gastosVariables,
        BigDecimal gastosSinClasificar, ContextoActual contextoActual,
        Comparacion comparacion, List<Evidencia> oportunidades) {
    public ResumenFinancieroIa { oportunidades = List.copyOf(oportunidades); }

    public record ContextoActual(CapacidadAhorroResponse.Estado estadoCapacidad,
            BigDecimal capacidadMensualEstimada, BigDecimal saldoDisponibleActual) {}
    public record Comparacion(LocalDate inicio, LocalDate fin, LocalDateTime cortePeriodo,
            AnalisisFinancieroResponse.EstadoDatos estadoDatos, long movimientosSinHora,
            BigDecimal ingresos, BigDecimal gastos, BigDecimal balance) {}
    public enum CategoriaPermitida {
        ARRIENDO, SERVICIOS_PUBLICOS, ALIMENTACION, TRANSPORTE, ENTRETENIMIENTO,
        SALUD, EDUCACION, OTROS, SIN_CLASIFICAR, OTRA_CATEGORIA
    }
    public record Evidencia(PatronesConsumoResponse.TipoOportunidad tipo, CategoriaPermitida categoria,
            BigDecimal total, BigDecimal porcentajeGastos, BigDecimal variables,
            long cantidad, long diasConGastosVariables, BigDecimal totalAnterior,
            BigDecimal variacionMonto, BigDecimal variacionPorcentaje) {}

    /** Solo campos explícitos, nunca serializar el análisis completo ni las recomendaciones con texto. */
    public static ResumenFinancieroIa desde(PatronesConsumoResponse patrones) {
        var r = patrones.resumen();
        var contexto = r.contextoActual();
        var c = patrones.comparacion();
        var comparacion = c == null ? null : new Comparacion(c.inicio(), c.fin(), c.cortePeriodo(),
                c.estadoDatos(), c.movimientosSinHora(), c.ingresos(), c.gastos(), c.balance());
        var evidencias = patrones.oportunidades().stream().map(o -> {
            var e = o.evidencia();
            return new Evidencia(o.tipo(), categoria(e), e.total(), e.porcentajeGastos(),
                    e.variables(), e.cantidad(), e.diasConGastosVariables(), e.totalAnterior(),
                    e.variacionMonto(), e.variacionPorcentaje());
        }).toList();
        return new ResumenFinancieroIa("COP", r.inicio(), r.fin(), r.cortePeriodo(), r.incluyeDiaEnCurso(),
                patrones.diasPeriodo(), r.estadoDatos(), r.cantidadIngresos(), r.cantidadGastos(),
                r.movimientosSinHora(), r.ingresos(), r.gastos(), r.balance(), r.gastosFijos(),
                r.gastosVariables(), r.gastosSinClasificar(),
                new ContextoActual(contexto.capacidadAhorro().estado(),
                        contexto.capacidadAhorro().capacidadMensual(), contexto.saldoDisponible()),
                comparacion, evidencias);
    }

    private static CategoriaPermitida categoria(PatronesConsumoResponse.Categoria c) {
        if (c.categoriaId() == null) return CategoriaPermitida.SIN_CLASIFICAR;
        // Únicamente los nombres del catálogo consolidado se transforman en etiquetas fijas.
        // Si se agrega una categoría con texto arbitrario, jamás se transmite ese texto.
        if (c.nombre() == null) return CategoriaPermitida.OTRA_CATEGORIA;
        return switch (c.nombre()) {
            case "Arriendo" -> CategoriaPermitida.ARRIENDO;
            case "Servicios públicos" -> CategoriaPermitida.SERVICIOS_PUBLICOS;
            case "Alimentación" -> CategoriaPermitida.ALIMENTACION;
            case "Transporte" -> CategoriaPermitida.TRANSPORTE;
            case "Entretenimiento" -> CategoriaPermitida.ENTRETENIMIENTO;
            case "Salud" -> CategoriaPermitida.SALUD;
            case "Educación" -> CategoriaPermitida.EDUCACION;
            case "Otros" -> CategoriaPermitida.OTROS;
            default -> CategoriaPermitida.OTRA_CATEGORIA;
        };
    }
}
