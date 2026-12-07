package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.dto.SimulacionMetaResponse.*;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Cuota;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Lectura consistente de una meta y alternativas temporales. Sin operaciones de escritura. */
@Service
public class SimulacionAhorroService {
    private static final BigDecimal CERO = new BigDecimal("0.00");
    private final MetaAhorroRepository metas;
    private final PerfilRepository perfiles;
    private final PlanAhorroRepository planes;
    private final CapacidadAhorroService capacidades;
    private final CalendarioAhorroService calendarios;
    private final ProyeccionAhorroService proyecciones;
    private final ViabilidadPlanService viabilidad;

    public SimulacionAhorroService(MetaAhorroRepository metas, PerfilRepository perfiles,
            PlanAhorroRepository planes, CapacidadAhorroService capacidades,
            CalendarioAhorroService calendarios, ProyeccionAhorroService proyecciones,
            ViabilidadPlanService viabilidad) {
        this.metas = metas; this.perfiles = perfiles; this.planes = planes;
        this.capacidades = capacidades; this.calendarios = calendarios;
        this.proyecciones = proyecciones; this.viabilidad = viabilidad;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SimulacionMetaResponse comparar(long usuario, long metaId, SimularMetaRequest solicitud) {
        return compararEn(usuario, metaId, solicitud, MovimientoFinancieroService.ahora());
    }

    // Instante único para comparar todos los escenarios y el crédito neto de las cuotas.
    SimulacionMetaResponse compararEn(long usuario, long metaId, SimularMetaRequest solicitud, LocalDateTime ahora) {
        var meta = metas.findByIdAndUsuarioId(metaId, usuario).orElseThrow(() ->
                new MovimientoException(HttpStatus.NOT_FOUND, "NOT_FOUND", "La meta no existe."));
        if (solicitud == null || solicitud.escenarios() == null || solicitud.escenarios().size() > 3) {
            throw MovimientoException.invalido("Indica entre cero y tres escenarios.");
        }
        if ("cancelada".equals(meta.getEstadoMeta())) {
            throw MovimientoException.conflicto("META_CANCELADA", "No se proyecta el cumplimiento de una meta cancelada.");
        }
        LocalDate hoy = ahora.toLocalDate(), inicio = meta.getFechaInicio(), limite = meta.getFechaLimite();
        BigDecimal objetivo = meta.getMontoObjetivo(), reserva = meta.getMontoActual();
        BigDecimal pendiente = objetivo.subtract(reserva).max(CERO);
        var capacidad = capacidades.calcular(perfiles.findByUsuarioId(usuario).orElse(null));
        var activos = planes.listarPorMeta(usuario, metaId).stream().filter(p -> "activo".equals(p.estado())).toList();
        if (activos.size() > 1 || (!activos.isEmpty() && !"en_progreso".equals(meta.getEstadoMeta()))) {
            throw MovimientoException.conflicto("PLANES_ACTIVOS_INCONSISTENTES", "Los planes activos no son consistentes con la meta.");
        }
        var plan = activos.isEmpty() ? null : activos.getFirst();
        var cuotas = plan == null ? List.<PlanAhorroRepository.CuotaPersistida>of() : planes.cuotas(usuario, plan.id(), ahora);
        LocalDate horizonte = limite.isBefore(hoy) ? hoy : limite;
        for (var q : cuotas) if (q.fecha().isAfter(horizonte)) horizonte = q.fecha();
        List<ProyeccionMetaResponse> proy = new ArrayList<>();
        List<Integer> plazos = new ArrayList<>();
        for (var e : solicitud.escenarios()) {
            if (e == null || e.frecuencia() == null) throw MovimientoException.invalido("Escenario incompleto.");
            int plazo = e.plazoMeses() == null ? meta.getPlazoMeses() : e.plazoMeses();
            if (plazo < 1 || plazo > 120) throw MovimientoException.invalido("El plazo debe estar entre 1 y 120 meses.");
            BigDecimal obj = e.montoObjetivo() == null ? objetivo : MovimientoFinancieroService.monto(e.montoObjetivo());
            BigDecimal aporte = aporteNoNegativo(e.montoAporte());
            LocalDate fin = inicio.plusMonths(plazo);
            proy.add(proyecciones.proyectar(obj, reserva, hoy, fin, e.frecuencia(), aporte));
            plazos.add(plazo);
            if (fin.isAfter(horizonte)) horizonte = fin;
        }
        var otros = planes.compromisosOtrosPlanes(usuario, metaId, YearMonth.from(horizonte).atEndOfMonth(), ahora);
        PlanVigente vigente = plan == null ? null : proyectarPlan(plan, cuotas, pendiente, hoy, limite, capacidad, otros);
        List<Alternativa> alternativas = new ArrayList<>();
        for (int i = 0; i < proy.size(); i++) {
            var p = proy.get(i);
            List<Cuota> distribucion = p.fechaLimite().isBefore(hoy) || p.aportePeriodico().signum() == 0
                    ? List.of() : calendarios.calcular(p.montoPendiente(), hoy, p.fechaLimite(),
                    p.frecuencia(), p.aportePeriodico()).cuotas();
            alternativas.add(new Alternativa(i + 1, plazos.get(i), p,
                    viabilidad.evaluarDistribucion(capacidad, hoy, distribucion, otros)));
        }
        return new SimulacionMetaResponse(usuario, metaId, meta.getEstadoMeta(), hoy, inicio, limite,
                objetivo, reserva, pendiente, capacidad, vigente, alternativas, List.of(
                "El plan vigente usa cuotas netas pendientes, no vuelve a sumar aportes registrados. Se supone pagar hoy las vencidas y las demás en su fecha, hasta cubrir la meta.",
                "Si las cuotas vigentes no cubren la meta, no se supone una extensión automática del plan.",
                "Las alternativas sustituyen hipotéticamente el plan de esta meta y cuentan el plazo desde la fecha de inicio original.",
                "La evaluación usa la capacidad mensual declarada y los compromisos pendientes de otras metas, incluyendo los vencidos en el mes actual. No garantiza saldo disponible.",
                "La viabilidad de las alternativas solo cubre las cuotas hasta su vencimiento, no las extensiones hipotéticas posteriores. Sin cuotas evaluables se devuelve una evaluación nula.",
                "Ningún resultado guarda cambios, reserva dinero ni confirma un plan."));
    }

    private PlanVigente proyectarPlan(PlanAhorroRepository.Plan plan,
            List<PlanAhorroRepository.CuotaPersistida> cuotas, BigDecimal pendiente, LocalDate hoy,
            LocalDate limite, CapacidadAhorroResponse capacidad, List<PlanAhorroRepository.Compromiso> otros) {
        BigDecimal total = CERO, vencido = CERO, restante = pendiente, hastaLimite = CERO;
        LocalDate estimada = pendiente.signum() == 0 ? hoy : null;
        List<Cuota> distribucion = new ArrayList<>();
        for (var q : cuotas.stream().sorted(Comparator.comparing(PlanAhorroRepository.CuotaPersistida::fecha)
                .thenComparingLong(PlanAhorroRepository.CuotaPersistida::id)).toList()) {
            BigDecimal neto = q.montoPendiente();
            if (neto.signum() <= 0) continue;
            total = total.add(neto);
            if (q.fecha().isBefore(hoy)) vencido = vencido.add(neto);
            BigDecimal aplicado = neto.min(restante);
            if (aplicado.signum() == 0) continue;
            LocalDate fecha = q.fecha().isBefore(hoy) ? hoy : q.fecha();
            distribucion.add(new Cuota(fecha, aplicado));
            restante = restante.subtract(aplicado);
            if (!fecha.isAfter(limite)) hastaLimite = hastaLimite.add(aplicado);
            if (restante.signum() == 0) estimada = fecha;
        }
        return new PlanVigente(plan.id(), plan.frecuencia(), plan.montoAporte(), total, vencido,
                pendiente.subtract(restante), restante, estimada,
                limite.isBefore(hoy) ? null : hastaLimite,
                limite.isBefore(hoy) ? null : pendiente.subtract(hastaLimite),
                viabilidad.evaluarDistribucion(capacidad, hoy, distribucion, otros));
    }

    private static BigDecimal aporteNoNegativo(String valor) {
        if (valor == null || !valor.matches("[0-9]{1,10}(\\.[0-9]{1,2})?")) {
            throw MovimientoException.invalido("Monto de aporte inválido.");
        }
        return new BigDecimal(valor).setScale(2);
    }
}
