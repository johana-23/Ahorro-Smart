package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse;
import com.smartahorro.smart_ahorro_api.dto.ViabilidadPlanResponse;
import com.smartahorro.smart_ahorro_api.dto.ViabilidadPlanResponse.Estado;
import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.PerfilRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository.Compromiso;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Calendario;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ViabilidadPlanService {
    private static final BigDecimal CERO = BigDecimal.ZERO.setScale(2);
    private final MetaAhorroRepository metas;
    private final PerfilRepository perfiles;
    private final PlanAhorroRepository planes;
    private final CapacidadAhorroService capacidades;
    private final CalendarioAhorroService calendarios;

    public ViabilidadPlanService(MetaAhorroRepository metas, PerfilRepository perfiles,
            PlanAhorroRepository planes, CapacidadAhorroService capacidades,
            CalendarioAhorroService calendarios) {
        this.metas = metas;
        this.perfiles = perfiles;
        this.planes = planes;
        this.capacidades = capacidades;
        this.calendarios = calendarios;
    }

    @Transactional(readOnly = true)
    public ViabilidadPlanResponse proponer(long usuario, long metaId, Frecuencia frecuencia,
            BigDecimal aporteElegido) {
        var ahora = MovimientoFinancieroService.ahora();
        var meta = metas.findByIdAndUsuarioId(metaId, usuario).orElseThrow(() ->
                new MovimientoException(HttpStatus.NOT_FOUND, "NOT_FOUND", "La meta no existe."));
        if (!"en_progreso".equals(meta.getEstadoMeta())) {
            throw MovimientoException.conflicto("META_NO_ACTIVA", "Solo se pueden planificar metas en progreso.");
        }
        var capacidad = capacidades.calcular(perfiles.findByUsuarioId(usuario).orElse(null));
        var requerido = calcularRequerido(meta, ahora.toLocalDate(), frecuencia);
        var compromisos = planes.compromisosOtrosPlanes(usuario, metaId, YearMonth.from(requerido.limite()).atEndOfMonth(), ahora);
        return evaluar(metaId, capacidad, requerido, aporteElegido, compromisos);
    }

    private Calendario calcularRequerido(MetaAhorro meta, LocalDate inicio, Frecuencia frecuencia) {
        return calendarios.calcular(meta.getMontoObjetivo().subtract(meta.getMontoActual()).max(CERO),
                inicio, meta.getFechaLimite(), frecuencia, null);
    }

    /** Único cálculo de viabilidad. No usa saldo real ni convierte cuotas en gastos. */
    ViabilidadPlanResponse evaluar(long metaId, CapacidadAhorroResponse capacidad,
            Calendario requerido, BigDecimal aporteElegido, List<Compromiso> compromisos) {
        var inicio = requerido.inicio();
        var limite = requerido.limite();
        var elegido = aporteElegido == null ? requerido : calendarios.calcular(requerido.montoPendiente(),
                inicio, limite, requerido.frecuencia(), aporteElegido);
        Map<YearMonth, BigDecimal> otros = new TreeMap<>();
        BigDecimal vencidos = CERO;
        for (var c : compromisos) {
            if (YearMonth.from(c.fecha()).isAfter(YearMonth.from(limite)) || c.pendiente().signum() <= 0) continue;
            boolean vencido = c.fecha().isBefore(inicio);
            if (vencido) vencidos = vencidos.add(c.pendiente());
            otros.merge(YearMonth.from(vencido ? inicio : c.fecha()), c.pendiente(), BigDecimal::add);
        }
        BigDecimal mensual = capacidad.capacidadMensual();
        BigDecimal sugerencia = null;
        Calendario sugerido = null;
        if (mensual != null) {
            sugerencia = requerido.aporteRequerido();
            if (estado(requerido, mensual, otros) != Estado.VIABLE) {
                // Límite conservador por cada mes real, no promedio semanal o quincenal.
                // Usar todos los vencimientos protege también las propuestas que no cubren el objetivo.
                Map<YearMonth, Integer> cantidades = new TreeMap<>();
                for (var fecha : calendarios.vencimientos(inicio, limite, requerido.frecuencia())) {
                    cantidades.merge(YearMonth.from(fecha), 1, Integer::sum);
                }
                for (var entrada : cantidades.entrySet()) {
                    BigDecimal libre = mensual.subtract(otros.getOrDefault(entrada.getKey(), CERO)).max(CERO);
                    sugerencia = sugerencia.min(libre.divide(BigDecimal.valueOf(entrada.getValue()), 2, RoundingMode.DOWN));
                }
            }
            if (sugerencia.signum() > 0) {
                sugerido = calendarios.calcular(requerido.montoPendiente(), inicio, limite,
                        requerido.frecuencia(), sugerencia);
            }
        }
        Map<YearMonth, BigDecimal> req = porMes(requerido);
        Map<YearMonth, BigDecimal> ele = porMes(elegido);
        Map<YearMonth, BigDecimal> sug = sugerido == null ? Map.of() : porMes(sugerido);
        List<ViabilidadPlanResponse.Mes> meses = new ArrayList<>();
        for (YearMonth mes = YearMonth.from(inicio); !mes.isAfter(YearMonth.from(limite)); mes = mes.plusMonths(1)) {
            BigDecimal comprometido = otros.getOrDefault(mes, CERO);
            meses.add(new ViabilidadPlanResponse.Mes(mes.toString(), comprometido,
                    mensual == null ? null : mensual.subtract(comprometido), req.getOrDefault(mes, CERO),
                    ele.getOrDefault(mes, CERO), sug.getOrDefault(mes, CERO)));
        }
        return new ViabilidadPlanResponse(metaId, capacidad, vencidos, sugerencia, requerido, elegido,
                sugerido, estado(requerido, mensual, otros), estado(elegido, mensual, otros), meses);
    }

    private static Map<YearMonth, BigDecimal> porMes(Calendario calendario) {
        return porMes(calendario.cuotas());
    }

    private static Map<YearMonth, BigDecimal> porMes(List<CalendarioAhorroService.Cuota> cuotas) {
        Map<YearMonth, BigDecimal> meses = new TreeMap<>();
        for (var cuota : cuotas) {
            meses.merge(YearMonth.from(cuota.fecha()), cuota.montoEsperado(), BigDecimal::add);
        }
        return meses;
    }

    private static Estado estado(Calendario calendario, BigDecimal mensual, Map<YearMonth, BigDecimal> otros) {
        return estado(porMes(calendario), mensual, otros);
    }

    private static Estado estado(Map<YearMonth, BigDecimal> distribucion, BigDecimal mensual, Map<YearMonth, BigDecimal> otros) {
        if (mensual == null) return Estado.INCOMPLETA;
        for (var mes : distribucion.entrySet()) {
            if (mes.getValue().compareTo(mensual.subtract(otros.getOrDefault(mes.getKey(), CERO))) > 0) {
                return Estado.NO_VIABLE;
            }
        }
        return Estado.VIABLE;
    }
    public record MesDistribucion(String periodo, BigDecimal otrosPlanes,
            BigDecimal capacidadRestante, BigDecimal aporteEvaluado) {}
    public record EvaluacionDistribucion(Estado viabilidad, List<MesDistribucion> meses) {
        public EvaluacionDistribucion { meses = List.copyOf(meses); }
    }

    /** Evalúa una distribución ya calculada, sin recalcular vencimientos ni proponer importes.
     * Sin aportes futuros no aplica una evaluación de viabilidad. */
    EvaluacionDistribucion evaluarDistribucion(CapacidadAhorroResponse capacidad, LocalDate inicio,
            List<CalendarioAhorroService.Cuota> cuotas, List<Compromiso> compromisos) {
        if (cuotas.isEmpty()) return null;
        var distribucion = porMes(cuotas);
        Map<YearMonth, BigDecimal> otros = new TreeMap<>();
        for (var c : compromisos) {
            if (c.pendiente().signum() > 0) {
                otros.merge(YearMonth.from(c.fecha().isBefore(inicio) ? inicio : c.fecha()),
                        c.pendiente(), BigDecimal::add);
            }
        }
        var mensual = capacidad.capacidadMensual();
        List<MesDistribucion> meses = new ArrayList<>();
        for (var entrada : distribucion.entrySet()) {
            BigDecimal comprometido = otros.getOrDefault(entrada.getKey(), CERO);
            meses.add(new MesDistribucion(entrada.getKey().toString(), comprometido,
                    mensual == null ? null : mensual.subtract(comprometido), entrada.getValue()));
        }
        return new EvaluacionDistribucion(estado(distribucion, mensual, otros), meses);
    }
}
