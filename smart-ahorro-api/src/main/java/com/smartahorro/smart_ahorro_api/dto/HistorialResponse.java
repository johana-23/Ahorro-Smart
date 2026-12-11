package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Los totales se limitan a los filtros declarados, nunca a la página. No son un saldo bancario. */
public record HistorialResponse(long usuarioId, String moneda, String zonaHoraria,
        LocalDate inicio, LocalDate fin, LocalDateTime cortePeriodo, boolean incluyeDiaEnCurso,
        FiltroHistorial filtros, int pagina, int tamano, long totalRegistros, long totalPaginas,
        Totales totales, List<RegistroHistorialResponse> registros, OpcionesConsultaFinanciera opciones) {
    public HistorialResponse { registros = List.copyOf(registros); }

    public record Totales(BigDecimal ingresos, BigDecimal gastos, BigDecimal balance,
            long cantidadIngresos, long cantidadGastos, long cantidadAportes,
            BigDecimal aportesNuevos, BigDecimal devoluciones,
            BigDecimal transferenciasNetasAReserva, BigDecimal variacionReservaDeclarada,
            long aportesConOrigenInconsistente, BigDecimal saldoInicialOriginalRegistrado,
            BigDecimal diferenciaAjustesSaldoInicial, long cantidadAjustesSaldoInicial,
            long cantidadVersionesPlan, long registrosSinHora) {}
}
