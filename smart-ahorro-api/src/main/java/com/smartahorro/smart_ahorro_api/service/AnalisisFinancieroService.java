package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse;
import com.smartahorro.smart_ahorro_api.dto.PatronesConsumoResponse;
import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.AnalisisPeriodoRepository;
import com.smartahorro.smart_ahorro_api.repository.PerfilRepository;


@Service
public class AnalisisFinancieroService {

    private final AnalisisPeriodoRepository periodos;
    private final PerfilRepository perfiles;
    private final CapacidadAhorroService capacidad;
    private final SaldoDisponibleService saldoDisponible;

    public AnalisisFinancieroService(
            AnalisisPeriodoRepository periodos, PerfilRepository perfiles,
            CapacidadAhorroService capacidad, SaldoDisponibleService saldoDisponible) {
        this.periodos = periodos;
        this.perfiles = perfiles;
        this.capacidad = capacidad;
        this.saldoDisponible = saldoDisponible;
    }

    /** Consulta sin escrituras, con una sola referencia temporal de Colombia. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AnalisisFinancieroResponse analizarPeriodo(long usuarioId, LocalDate inicio, LocalDate fin) {
        return analizarPeriodo(usuarioId, inicio, fin, MovimientoFinancieroService.ahora());
    }

    /** Instante explícito para reutilización interna y pruebas deterministas; no proviene del cliente. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AnalisisFinancieroResponse analizarPeriodo(long usuarioId, LocalDate inicio, LocalDate fin,
            LocalDateTime ahora) {
        ahora = ahora.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        LocalDate hoy = ahora.toLocalDate();
        if (inicio == null && fin == null) {
            inicio = hoy.withDayOfMonth(1);
            fin = hoy;
        }
        if (inicio == null || fin == null || inicio.isAfter(fin) || fin.isAfter(hoy)
                || inicio.getYear() < 1000) {
            throw MovimientoException.invalido("Indica un período válido, con ambas fechas y sin fechas futuras.");
        }
        LocalDateTime corte = fin.equals(hoy) ? ahora : fin.atTime(23, 59, 59, 999999000);
        var ingresos = periodos.ingresos(usuarioId, inicio, corte);
        var gastos = periodos.gastos(usuarioId, inicio, corte);
        EstadoDatos estado = ingresos.cantidad() == 0
                ? (gastos.cantidad() == 0 ? EstadoDatos.SIN_MOVIMIENTOS : EstadoDatos.SOLO_GASTOS)
                : (gastos.cantidad() == 0 ? EstadoDatos.SOLO_INGRESOS : EstadoDatos.CON_MOVIMIENTOS);
        BigDecimal porcentajeVariable = gastos.total().signum() == 0 ? null
                : gastos.variables().multiply(BigDecimal.valueOf(100))
                    .divide(gastos.total(), 1, RoundingMode.HALF_UP);
        var estimacion = capacidad.calcular(perfiles.findByUsuarioId(usuarioId).orElse(null));
        var saldo = saldoDisponible.calcular(usuarioId, ahora);
        return new AnalisisFinancieroResponse(usuarioId, "COP", "America/Bogota", inicio, fin, corte,
                fin.equals(hoy), ingresos.total(), gastos.total(), ingresos.total().subtract(gastos.total()),
                ingresos.cantidad(), gastos.cantidad(), gastos.fijos(), gastos.variables(), porcentajeVariable,
                gastos.sinClasificar(), gastos.cantidadSinClasificar(), ingresos.sinHora() + gastos.sinHora(),
                estado, new AnalisisFinancieroResponse.ContextoActual(ahora, estimacion, saldo.monto(), saldo.fechaReferencia()));
    }

    // Adaptador temporal del contrato anterior. El resumen tipado es la fuente única.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> generar(Long usuarioId) {
        return generar(usuarioId, MovimientoFinancieroService.ahora());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> generar(Long usuarioId, LocalDate hoy) {
        LocalDateTime ahora = MovimientoFinancieroService.ahora();
        return generar(usuarioId, hoy.equals(ahora.toLocalDate()) ? ahora : hoy.atTime(LocalTime.MAX));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> generar(Long usuarioId, LocalDateTime ahora) {
        return resumenCompatible(analizarPeriodo(usuarioId, null, null, ahora));
    }

    /** Usar dentro de la misma transacción de lectura que produjo el resumen. */
    @Transactional(readOnly = true, propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Map<String, Object> resumenCompatible(AnalisisFinancieroResponse resumen) {
        var top = periodos.categorias(resumen.usuarioId(), resumen.inicio(), resumen.cortePeriodo())
                .stream().findFirst().orElse(null);
        return mapaCompatible(resumen, top == null ? null : top.nombre(), top == null ? null : top.total());
    }

    /** El dashboard ya dispone de las categorías ordenadas: no repetir la consulta. */
    public Map<String, Object> resumenCompatible(PatronesConsumoResponse patrones) {
        var top = patrones.categorias().stream().findFirst().orElse(null);
        return mapaCompatible(patrones.resumen(), top == null ? null : top.nombre(), top == null ? null : top.total());
    }

    private static Map<String, Object> mapaCompatible(AnalisisFinancieroResponse resumen,
            String categoriaTop, BigDecimal montoTop) {
        Map<String, Object> resultado = new HashMap<>();
        resultado.put("inicio", resumen.inicio().toString());
        resultado.put("fin", resumen.fin().toString());
        resultado.put("ingresos_mes", resumen.ingresos());
        resultado.put("gastos_mes", resumen.gastos());
        resultado.put("balance_mes", resumen.balance());
        resultado.put("gasto_fijo", resumen.gastosFijos());
        resultado.put("gasto_variable", resumen.gastosVariables());
        // Compatibilidad del mapa anterior; el DTO tipado conserva null cuando no hay gasto.
        resultado.put("porcentaje_variable", resumen.porcentajeVariable() == null
                ? BigDecimal.ZERO : resumen.porcentajeVariable());
        resultado.put("categoria_top", categoriaTop);
        resultado.put("categoria_top_monto", montoTop);
        return resultado;
    }
}
