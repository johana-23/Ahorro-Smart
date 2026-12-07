package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.dto.ConfirmarPlanRequest;
import com.smartahorro.smart_ahorro_api.dto.MovimientoConfirmacionResponse;
import com.smartahorro.smart_ahorro_api.dto.ViabilidadPlanResponse;
import java.util.Objects;
import java.util.List;
import java.math.BigDecimal;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository.CuotaPersistida;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository.Plan;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Confirmación y transiciones de planes. No son movimientos financieros. */
@Service
public class PlanAhorroService {
    private final PlanAhorroRepository planes;
    private final MovimientoFinancieroService finanzas;

    private final ViabilidadPlanService viabilidad;
    private final IdempotenciaMovimientoService idempotencia;
    private final MetaAhorroService metas;

    public PlanAhorroService(PlanAhorroRepository planes, MovimientoFinancieroService finanzas,
            ViabilidadPlanService viabilidad, IdempotenciaMovimientoService idempotencia, MetaAhorroService metas) {
        this.planes = planes;
        this.finanzas = finanzas;
        this.viabilidad = viabilidad;
        this.idempotencia = idempotencia;
        this.metas = metas;
    }

    public record Historial(long usuarioId, long metaId, List<Plan> planes) {}
    public record Propuesta(long usuarioId, long metaId, Long planActivoId, ViabilidadPlanResponse evaluacion) {}
    public record Detalle(long usuarioId, Plan plan, List<CuotaPersistida> cuotas) {}
    public record EstadoPlan(long usuarioId, Plan plan) {}

    @Transactional(readOnly = true)
    public Historial listar(long usuario, long metaId) {
        metas.consultar(usuario, metaId); // Distingue meta ajena/inexistente de historial vacío.
        return new Historial(usuario, metaId, planes.listarPorMeta(usuario, metaId));
    }

    @Transactional(readOnly = true)
    public Detalle detalle(long usuario, long planId) {
        var plan = propio(usuario, planId);
        return new Detalle(usuario, plan, planes.cuotas(usuario, planId));
    }

    @Transactional(readOnly = true)
    public Propuesta proponer(long usuario, long metaId, Frecuencia frecuencia, BigDecimal monto) {
        var evaluacion = viabilidad.proponer(usuario, metaId, frecuencia, monto);
        // Sin monto elegido, evaluar la recomendación positiva cuando exista. Si no existe,
        // mostrar el requerido como escenario teórico, nunca como recomendación.
        if (monto == null && evaluacion.aporteSugerido() != null && evaluacion.aporteSugerido().signum() > 0
                && evaluacion.aporteSugerido().compareTo(evaluacion.elegido().aporteEvaluado()) != 0) {
            evaluacion = viabilidad.proponer(usuario, metaId, frecuencia, evaluacion.aporteSugerido());
        }
        var activos = planes.listarPorMeta(usuario, metaId).stream()
                .filter(p -> "activo".equals(p.estado())).toList();
        if (activos.size() > 1) throw MovimientoException.conflicto("PLANES_ACTIVOS_INCONSISTENTES", "La meta tiene más de un plan activo.");
        return new Propuesta(usuario, metaId, activos.isEmpty() ? null : activos.getFirst().id(), evaluacion);
    }

    /** El bloqueo del usuario serializa el cálculo, el reemplazo y la confirmación.
     * El reintento se resuelve antes de leer el estado actual de la meta o del plan.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse confirmar(long usuario, long metaId, ConfirmarPlanRequest request) {
        finanzas.bloquear(usuario);
        if (request == null || metaId <= 0 || request.frecuencia() == null
                || request.aceptaAdvertencias() == null) {
            throw MovimientoException.invalido("Datos de confirmación de plan incompletos.");
        }
        var monto = MovimientoFinancieroService.monto(request.montoAporte());
        Long anterior = request.planAnteriorId();
        String destino = request.estadoAnterior();
        if ((anterior == null && destino != null) || (anterior != null && (anterior <= 0
                || !("pausado".equals(destino) || "finalizado".equals(destino))))) {
            throw MovimientoException.invalido("Indica el plan anterior y su estado de destino, o ninguno de los dos.");
        }
        String clave = idempotencia.clave(request.claveIdempotencia());
        String hash = idempotencia.hash("plan", metaId, request.frecuencia().name(), monto.toPlainString(),
                anterior == null ? "sin-plan" : anterior.toString(), destino == null ? "sin-estado" : destino,
                request.aceptaAdvertencias());
        var repetida = idempotencia.repetida(usuario, clave, "plan", hash);
        if (repetida.isPresent()) return repetida.get();

        // Recalcular con el perfil, los compromisos y la meta actuales; nunca confiar en
        // las cifras de una propuesta enviada por Laravel. La consulta participa en esta transacción.
        var evaluacion = viabilidad.proponer(usuario, metaId, request.frecuencia(), monto);
        var activos = planes.listarPorMeta(usuario, metaId).stream()
                .filter(p -> "activo".equals(p.estado())).toList();
        if (activos.size() > 1) {
            throw MovimientoException.conflicto("PLANES_ACTIVOS_INCONSISTENTES", "La meta tiene más de un plan activo.");
        }
        Long activo = activos.isEmpty() ? null : activos.getFirst().id();
        if (!Objects.equals(anterior, activo)) {
            throw MovimientoException.conflicto("PLAN_ACTIVO_CAMBIO", "El plan activo cambió. Consulta nuevamente la meta.");
        }
        var calendario = evaluacion.elegido();
        if (calendario.cuotas().isEmpty()) {
            throw MovimientoException.conflicto("PLAN_SIN_CUOTAS", "La meta no tiene un importe pendiente que planificar.");
        }
        boolean advertencia = evaluacion.viabilidadElegido() != ViabilidadPlanResponse.Estado.VIABLE
                || !calendario.cubreObjetivo();
        if (advertencia && !request.aceptaAdvertencias()) {
            throw MovimientoException.conflicto("PLAN_REQUIERE_CONFIRMACION", "Revisa la viabilidad y la cobertura del objetivo antes de confirmar.");
        }
        if (activo != null) planes.cambiarEstadoActivo(usuario, activo, destino);
        long id = planes.crearConCuotas(usuario, metaId, evaluacion.aporteSugerido(),
                evaluacion.aporteSugerido() != null && evaluacion.aporteSugerido().signum() > 0
                        ? request.frecuencia() : null,
                evaluacion.capacidad().capacidadMensual(), calendario);
        return idempotencia.confirmar(usuario, clave, "plan", hash, id, MovimientoFinancieroService.ahora());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Plan pausar(long usuario, long planId) {
        return cambiar(usuario, planId, "pausado");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Plan finalizar(long usuario, long planId) {
        return cambiar(usuario, planId, "finalizado");
    }

    private Plan cambiar(long usuario, long planId, String destino) {
        finanzas.bloquear(usuario);
        var plan = propio(usuario, planId);
        // Repetir la misma transición no cambia fechas ni el historial.
        if (destino.equals(plan.estado())) return plan;
        if (!"activo".equals(plan.estado())) {
            throw MovimientoException.conflicto("PLAN_NO_ACTIVO", "Solo un plan activo puede cambiar a este estado.");
        }
        planes.cambiarEstadoActivo(usuario, planId, destino);
        return propio(usuario, planId);
    }

    private Plan propio(long usuario, long planId) {
        return planes.buscar(usuario, planId).orElseThrow(() ->
                new MovimientoException(HttpStatus.NOT_FOUND, "NOT_FOUND", "El plan no existe."));
    }
}
