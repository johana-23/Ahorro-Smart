package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse;
import com.smartahorro.smart_ahorro_api.dto.PatronesConsumoResponse;
import com.smartahorro.smart_ahorro_api.dto.PatronesConsumoResponse.*;
import com.smartahorro.smart_ahorro_api.repository.AnalisisPeriodoRepository;
import com.smartahorro.smart_ahorro_api.repository.AnalisisPeriodoRepository.CategoriaGastos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PatronesConsumoService {
    private final AnalisisFinancieroService analisis;
    private final AnalisisPeriodoRepository periodos;

    public PatronesConsumoService(AnalisisFinancieroService analisis, AnalisisPeriodoRepository periodos) {
        this.analisis = analisis;
        this.periodos = periodos;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PatronesConsumoResponse analizar(long usuarioId, LocalDate inicio, LocalDate fin) {
        return analizar(usuarioId, inicio, fin, MovimientoFinancieroService.ahora());
    }

    /** El instante explícito es interno; no se recibe del cliente. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PatronesConsumoResponse analizar(long usuarioId, LocalDate inicio, LocalDate fin, LocalDateTime ahora) {
        var actual = analisis.analizarPeriodo(usuarioId, inicio, fin, ahora);
        long dias = ChronoUnit.DAYS.between(actual.inicio(), actual.fin()) + 1;
        var anteriores = new HashMap<Long, CategoriaGastos>();
        Comparacion comparacion = comparar(usuarioId, actual, dias, anteriores);
        List<Categoria> categorias = periodos.categorias(usuarioId, actual.inicio(), actual.cortePeriodo())
                .stream().map(c -> categoria(c, actual.gastos(), comparacion, anteriores)).toList();
        return new PatronesConsumoResponse(actual, dias, categorias, comparacion, oportunidades(categorias));
    }

    private Comparacion comparar(long usuarioId, AnalisisFinancieroResponse actual, long dias,
            Map<Long, CategoriaGastos> anteriores) {
        LocalDate inicio = actual.inicio().minusDays(dias);
        // MySQL DATE comienza en 1000; no se inventa una comparación fuera de rango.
        if (inicio.getYear() < 1000) return null;
        LocalDate fin = actual.inicio().minusDays(1);
        LocalDateTime corte = fin.atTime(actual.cortePeriodo().toLocalTime());
        var ingresos = periodos.ingresos(usuarioId, inicio, corte);
        var gastos = periodos.gastos(usuarioId, inicio, corte);
        for (var c : periodos.categorias(usuarioId, inicio, corte)) anteriores.put(c.categoriaId(), c);
        var estado = ingresos.cantidad() == 0
                ? (gastos.cantidad() == 0 ? AnalisisFinancieroResponse.EstadoDatos.SIN_MOVIMIENTOS
                        : AnalisisFinancieroResponse.EstadoDatos.SOLO_GASTOS)
                : (gastos.cantidad() == 0 ? AnalisisFinancieroResponse.EstadoDatos.SOLO_INGRESOS
                        : AnalisisFinancieroResponse.EstadoDatos.CON_MOVIMIENTOS);
        BigDecimal balance = ingresos.total().subtract(gastos.total());
        BigDecimal diferenciaIngresos = actual.ingresos().subtract(ingresos.total());
        BigDecimal diferenciaGastos = actual.gastos().subtract(gastos.total());
        return new Comparacion(inicio, fin, corte, ingresos.cantidad(), gastos.cantidad(),
                ingresos.sinHora() + gastos.sinHora(), estado, ingresos.total(), gastos.total(), balance,
                diferenciaIngresos, diferenciaGastos, actual.balance().subtract(balance),
                porcentaje(diferenciaIngresos, ingresos.total()), porcentaje(diferenciaGastos, gastos.total()));
    }

    private Categoria categoria(CategoriaGastos c, BigDecimal total, Comparacion comparacion,
            Map<Long, CategoriaGastos> anteriores) {
        var anterior = anteriores.get(c.categoriaId());
        BigDecimal previo = comparacion == null ? null : anterior == null ? BigDecimal.ZERO : anterior.total();
        BigDecimal variacion = previo == null ? null : c.total().subtract(previo);
        return new Categoria(c.categoriaId(), c.nombre(), c.total(), c.cantidad(), c.fijos(), c.variables(),
                c.diasConGastos(), c.diasConGastosVariables(),
                c.total().divide(BigDecimal.valueOf(c.cantidad()), 2, RoundingMode.HALF_UP),
                porcentaje(c.total(), total), previo, variacion, porcentaje(variacion, previo));
    }

    private static BigDecimal porcentaje(BigDecimal numerador, BigDecimal base) {
        return numerador == null || base == null || base.signum() <= 0 ? null
                : numerador.multiply(BigDecimal.valueOf(100)).divide(base, 2, RoundingMode.HALF_UP);
    }

    private static List<Oportunidad> oportunidades(List<Categoria> categorias) {
        List<Oportunidad> resultado = new ArrayList<>();
        // La distribución incluye los gastos sin clasificar, pero no los interpreta como una categoría real.
        categorias.stream().filter(c -> c.categoriaId() != null && c.total().signum() > 0)
                .findFirst().ifPresent(c -> resultado.add(new Oportunidad(TipoOportunidad.MAYOR_CONCENTRACION, c)));
        categorias.stream().filter(c -> c.categoriaId() != null && c.diasConGastosVariables() >= 2
                        && c.variables().signum() > 0)
                .max(Comparator.comparing(Categoria::variables).thenComparing(Categoria::categoriaId, Comparator.reverseOrder()))
                .ifPresent(c -> resultado.add(new Oportunidad(TipoOportunidad.VARIABLE_REPETIDO, c)));
        categorias.stream().filter(c -> c.categoriaId() != null && c.totalAnterior() != null
                        && c.totalAnterior().signum() > 0 && c.variacionMonto().signum() > 0)
                .max(Comparator.comparing(Categoria::variacionMonto).thenComparing(Categoria::categoriaId, Comparator.reverseOrder()))
                .ifPresent(c -> resultado.add(new Oportunidad(TipoOportunidad.AUMENTO_CATEGORIA, c)));
        categorias.stream().filter(c -> c.categoriaId() == null)
                .findFirst().ifPresent(c -> resultado.add(new Oportunidad(TipoOportunidad.SIN_CLASIFICAR, c)));
        return resultado;
    }
}
