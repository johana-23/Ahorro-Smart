package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.ReporteResponse;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.AnalisisPeriodoRepository;
import com.smartahorro.smart_ahorro_api.repository.AnalisisPeriodoRepository.MesMovimiento;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReporteFinancieroService {
    public static final int MAX_MESES = 120;
    private static final BigDecimal CERO = new BigDecimal("0.00");
    private static final MesMovimiento VACIO = new MesMovimiento(0, CERO, 0);
    private final AnalisisFinancieroService analisis;
    private final AnalisisPeriodoRepository periodos;
    private final ReporteAhorroService ahorro;
    private final HistorialFinancieroService historial;

    public ReporteFinancieroService(AnalisisFinancieroService analisis, AnalisisPeriodoRepository periodos, ReporteAhorroService ahorro, HistorialFinancieroService historial) {
        this.analisis = analisis;
        this.periodos = periodos;
        this.ahorro = ahorro;
        this.historial = historial;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteResponse consultar(long usuarioId, LocalDate inicio, LocalDate fin) {
        return consultar(usuarioId, inicio, fin, MovimientoFinancieroService.ahora());
    }

    /** El instante explícito es interno, no un parámetro de la futura API REST. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteResponse consultar(long usuarioId, LocalDate inicio, LocalDate fin, LocalDateTime ahora) {
        if (usuarioId <= 0 || ahora == null) {
            throw MovimientoException.invalido("Consulta de reporte inválida.");
        }
        ahora = ahora.truncatedTo(ChronoUnit.MICROS);
        LocalDate hoy = ahora.toLocalDate();
        if (inicio == null && fin == null) {
            inicio = hoy.withDayOfMonth(1).minusMonths(5);
            fin = hoy;
        }
        if (inicio == null || fin == null || inicio.isAfter(fin) || fin.isAfter(hoy)
                || inicio.getYear() < 1000 || fin.getYear() > 9999) {
            throw MovimientoException.invalido("Indica ambas fechas, en orden y sin fechas futuras.");
        }
        YearMonth primero = YearMonth.from(inicio), ultimo = YearMonth.from(fin);
        if (ChronoUnit.MONTHS.between(primero, ultimo) + 1 > MAX_MESES) {
            throw MovimientoException.invalido("El reporte gráfico admite hasta 120 meses calendario. Reduce el período.");
        }
        var resumen = analisis.analizarPeriodo(usuarioId, inicio, fin, ahora);
        var ingresos = porMes(periodos.ingresosPorMes(usuarioId, inicio, resumen.cortePeriodo()));
        var gastos = porMes(periodos.gastosPorMes(usuarioId, inicio, resumen.cortePeriodo()));
        List<ReporteResponse.Mes> meses = new ArrayList<>();
        for (YearMonth mes = primero; !mes.isAfter(ultimo); mes = mes.plusMonths(1)) {
            LocalDate desde = mes.equals(primero) ? inicio : mes.atDay(1);
            LocalDate hasta = mes.equals(ultimo) ? fin : mes.atEndOfMonth();
            LocalDateTime corte = mes.equals(ultimo) ? resumen.cortePeriodo()
                    : hasta.atTime(23, 59, 59, 999999000);
            boolean parcial = !desde.equals(mes.atDay(1)) || !hasta.equals(mes.atEndOfMonth())
                    || hasta.equals(hoy);
            var i = ingresos.getOrDefault(mes, VACIO);
            var g = gastos.getOrDefault(mes, VACIO);
            meses.add(new ReporteResponse.Mes(mes.toString(), desde, hasta, corte, parcial,
                    i.total(), g.total(), i.total().subtract(g.total()), i.cantidad(), g.cantidad()));
        }
        var categorias = periodos.categorias(usuarioId, inicio, resumen.cortePeriodo()).stream()
                .map(c -> new ReporteResponse.Categoria(c.categoriaId(), c.nombre(), c.total(), c.cantidad(),
                        porcentaje(c.total(), resumen.gastos()), c.fijos(), c.variables())).toList();
        return new ReporteResponse(resumen, meses, categorias, ahorro.consultar(resumen));
    }

    public record Exportacion(ReporteResponse reporte, com.smartahorro.smart_ahorro_api.dto.HistorialResponse historial) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Exportacion exportar(long usuario, LocalDate inicio, LocalDate fin) {
        var ahora = MovimientoFinancieroService.ahora();
        var reporte = consultar(usuario, inicio, fin, ahora);
        var resumen = reporte.resumen();
        if ((long) reporte.ahorro().metas().size() + reporte.ahorro().planes().size() > 500) {
            throw MovimientoException.invalido("La exportación admite hasta 500 metas y versiones de planes en conjunto.");
        }
        var detalle = historial.exportar(usuario, resumen.inicio(), resumen.fin(),
                com.smartahorro.smart_ahorro_api.dto.FiltroHistorial.todos(), ahora);
        return new Exportacion(reporte, detalle);
    }

    private static Map<YearMonth, MesMovimiento> porMes(List<MesMovimiento> filas) {
        Map<YearMonth, MesMovimiento> resultado = new HashMap<>();
        for (var fila : filas) resultado.put(YearMonth.of(fila.mes() / 100, fila.mes() % 100), fila);
        return resultado;
    }

    private static BigDecimal porcentaje(BigDecimal monto, BigDecimal total) {
        return total.signum() <= 0 ? null : monto.multiply(BigDecimal.valueOf(100))
                .divide(total, 1, RoundingMode.HALF_UP);
    }
}
