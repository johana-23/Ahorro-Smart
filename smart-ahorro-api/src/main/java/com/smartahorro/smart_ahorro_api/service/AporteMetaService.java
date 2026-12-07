package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegistrarAporteRequest;
import com.smartahorro.smart_ahorro_api.dto.CorregirAporteRequest;
import com.smartahorro.smart_ahorro_api.dto.AjustarAhorroInicialRequest;
import com.smartahorro.smart_ahorro_api.dto.CancelarMetaRequest;
import com.smartahorro.smart_ahorro_api.dto.DevolverAportesRequest;
import java.math.BigDecimal;
import com.smartahorro.smart_ahorro_api.dto.MovimientoConfirmacionResponse;
import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.AporteMetaRepository;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import java.time.LocalDateTime;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Transferencias auditables. Ninguna operación registra ingresos o gastos. */
@Service
public class AporteMetaService {
    private final AporteMetaRepository aportes;
    private final MetaAhorroRepository metas;
    private final PlanAhorroRepository planes;
    private final MovimientoFinancieroService finanzas;
    private final IdempotenciaMovimientoService idempotencia;
    private final AlertasAhorroService alertas;

    public AporteMetaService(AporteMetaRepository aportes, MetaAhorroRepository metas,
            PlanAhorroRepository planes, MovimientoFinancieroService finanzas,
            IdempotenciaMovimientoService idempotencia, AlertasAhorroService alertas) {
        this.aportes = aportes; this.metas = metas; this.planes = planes;
        this.finanzas = finanzas; this.idempotencia = idempotencia; this.alertas = alertas;
    }

    private MetaAhorro propia(long usuario, long metaId) {
        return metas.findByIdAndUsuarioId(metaId, usuario).orElseThrow(() ->
                new MovimientoException(HttpStatus.NOT_FOUND, "NOT_FOUND", "La meta no existe."));
    }

    /** Reutilizar este espacio de claves para futuras operaciones de aporte y corrección. */
    private String claveAporte(long usuario, String clave) {
        return idempotencia.hash("aporte-meta", usuario, idempotencia.clave(clave));
    }

    private static String descripcion(String texto) {
        if (texto == null || texto.isBlank()) return null;
        return MovimientoFinancieroService.texto(texto, 200);
    }

    private ReglasAportes.Efectos verificarReserva(long usuario, MetaAhorro meta, LocalDateTime ahora) {
        var saldo = aportes.reservaVerificada(usuario, meta.getId(), ahora);
        if (meta.getMontoActual() == null || saldo.reserva().compareTo(meta.getMontoActual()) != 0) {
            throw MovimientoException.conflicto("RESERVA_INCONSISTENTE", "El ahorro reservado no coincide con el historial. Requiere revisión.");
        }
        return saldo;
    }

    public record FilaAporte(long id, long metaId, Long cuotaId, String monto, LocalDateTime fecha,
            String descripcion, String tipo, Long origenId, String tipoOrigen, String motivo) {}

    public record Historial(long usuarioId, long metaId, java.util.List<FilaAporte> contenido,
            int pagina, int tamano, long totalElementos, int totalPaginas,
            boolean reservaConciliada, String ahorroInicial, String aportesNetos, String disponible) {}

    /** Consulta sin escrituras; incluso una reserva inconsistente conserva el historial visible. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Historial historial(long usuario, long metaId, int page, int size) {
        var pagina = MovimientoFinancieroService.pagina(page, size);
        var meta = propia(usuario, metaId);
        var ahora = MovimientoFinancieroService.ahora();
        ReglasAportes.Efectos reserva = null;
        try {
            reserva = verificarReserva(usuario, meta, ahora);
        } catch (MovimientoException e) {
            // No corregir automáticamente una historia inconsistente ni ocultar sus registros.
        }
        var estado = finanzas.estado(usuario, ahora);
        var filas = aportes.historial(usuario, metaId, page, size).stream().map(a ->
                new FilaAporte(a.id(), a.metaId(), a.cuotaId(), a.monto().setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString(), a.fecha(),
                        a.descripcion(), a.tipo(), a.origenId(), a.tipoOrigen(), a.motivo())).toList();
        long total = aportes.contarPorMeta(usuario, metaId);
        int paginas = (int) Math.min(Integer.MAX_VALUE, total / size + (total % size == 0 ? 0 : 1));
        return new Historial(usuario, metaId, filas, pagina.getPageNumber(), pagina.getPageSize(), total, paginas,
                reserva != null, reserva == null ? null : reserva.inicial().setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString(),
                reserva == null ? null : reserva.nuevosNetos().setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString(),
                estado.saldo() == null ? null : estado.saldo().setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString());
    }

    /** La ruta anidada identifica la meta y el movimiento. Su relación es inmutable. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse corregirEnMeta(long usuario, long metaId, long aporteId,
            CorregirAporteRequest request, boolean compensar) {
        finanzas.bloquear(usuario);
        var origen = aportes.buscar(usuario, aporteId).orElseThrow(MovimientoException::noEncontrado);
        if (origen.metaId() != metaId) throw MovimientoException.noEncontrado();
        return corregirTransferencia(usuario, aporteId, request, compensar);
    }

    /** Aporte libre o vinculado a cuota.
     * La confirmación se devuelve después de completar la transacción de Spring.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse registrar(long usuario, long metaId, RegistrarAporteRequest request) {
        finanzas.bloquear(usuario);
        if (request == null || metaId <= 0) throw MovimientoException.invalido("Datos del aporte inválidos.");
        var monto = ReglasAportes.montoPositivo(MovimientoFinancieroService.monto(request.monto()));
        var texto = descripcion(request.descripcion());
        Long cuotaId = request.cuotaId();
        if (cuotaId != null && cuotaId <= 0) throw MovimientoException.invalido("Identificador de cuota inválido.");
        String clave = claveAporte(usuario, request.claveIdempotencia());
        var anterior = aportes.buscarPorClave(usuario, clave);
        if (anterior.isPresent()) {
            var a = anterior.get();
            if (a.metaId() != metaId || !"normal".equals(a.tipo()) || !Objects.equals(a.cuotaId(), cuotaId)
                    || a.monto().compareTo(monto) != 0 || !Objects.equals(a.descripcion(), texto)) {
                throw MovimientoException.conflicto("IDEMPOTENCIA_CONFLICTO", "La clave ya corresponde a otro aporte.");
            }
            return new MovimientoConfirmacionResponse(usuario, a.id(), "aporte", true, true);
        }
        var meta = propia(usuario, metaId);
        var ahora = MovimientoFinancieroService.ahora();
        verificarReserva(usuario, meta, ahora);
        var estado = finanzas.estado(usuario, ahora);
        var resultado = ReglasAportes.validarNuevo(meta, estado, monto);
        // La cuota es opcional. Un aporte libre nunca paga automáticamente una cuota.
        if (cuotaId != null) {
            var cuota = planes.buscarCuota(usuario, cuotaId, ahora).orElseThrow(MovimientoException::noEncontrado);
            if (cuota.metaId() != metaId) throw MovimientoException.noEncontrado();
            if (!"activo".equals(cuota.estadoPlan())) {
                throw MovimientoException.conflicto("PLAN_NO_ACTIVO", "Solo se admiten aportes a cuotas de planes activos.");
            }
            if (cuota.montoEsperado().signum() <= 0 || cuota.montoRegistrado().compareTo(cuota.montoEsperado()) > 0) {
                throw MovimientoException.conflicto("CUOTA_INCONSISTENTE", "Revisa el historial de la cuota.");
            }
            if (monto.compareTo(cuota.montoPendiente()) > 0) {
                throw MovimientoException.conflicto("APORTE_SUPERA_CUOTA", "El aporte supera el pendiente de la cuota.");
            }
        }
        long id = aportes.registrarNormal(usuario, metaId, monto, ahora, texto, clave, cuotaId);
        // Actualizar antes de marcar cumplido el plan, incluso cuando este sea el último aporte.
        if (cuotaId != null) planes.actualizarCumplimientoCuota(usuario, cuotaId, ahora);
        meta.aplicarAporteValidado(resultado.reservaPosterior());
        metas.saveAndFlush(meta);
        if ("cumplida".equals(meta.getEstadoMeta())) planes.cumplirActivoPorMeta(usuario, metaId);
        verificarReserva(usuario, meta, ahora);
        var posterior = finanzas.estado(usuario, ahora).saldo();
        if (posterior == null || posterior.compareTo(resultado.disponiblePosterior()) != 0) {
            throw new IllegalStateException("El disponible persistido no coincide con la transferencia validada");
        }
        alertas.evaluarProgreso(usuario, meta.getId());
        return new MovimientoConfirmacionResponse(usuario, id, "aporte", true, false);
    }
    /** El reembolso debe corresponder a fondos efectivamente debitados después del corte.
     * Una historia no conciliada se conserva y se rechaza el crédito hasta revisarla. */
    private BigDecimal validarDevolucion(long usuario, MetaAhorro meta,
            MovimientoFinancieroService.Estado estado, BigDecimal monto) {
        ReglasAportes.montoPositivo(monto);
        if (estado.inicial() == null) throw MovimientoException.conflicto("SALDO_NO_CONFIGURADO",
                "Configura el saldo inicial antes de devolver fondos.");
        if (estado.saldo() == null) throw MovimientoException.conflicto("SALDO_NO_CALCULABLE",
                "Aclara el saldo disponible antes de devolver fondos.");
        var efecto = ReglasAportes.efectoDisponible(estado,
                ReglasAportes.efectos("devolucion", null, monto), estado.ahora());
        if (efecto == null || efecto.compareTo(monto) != 0
                || aportes.efectoDisponibleMeta(usuario, meta.getId(), estado).compareTo(monto.negate()) != 0) {
            throw MovimientoException.conflicto("DEVOLUCION_FUERA_CORTE",
                    "No se puede conciliar la devolución con las transferencias posteriores al corte.");
        }
        return estado.saldo().add(monto);
    }

    private void verificarDisponible(long usuario, LocalDateTime ahora, BigDecimal esperado) {
        var posterior = finanzas.estado(usuario, ahora).saldo();
        if (posterior == null || posterior.compareTo(esperado) != 0) {
            throw new IllegalStateException("El disponible persistido no coincide con la devolución validada");
        }
    }

    /** La cancelación sin devolución también tiene confirmación idempotente. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse cancelar(long usuario, long metaId, CancelarMetaRequest request) {
        finanzas.bloquear(usuario);
        if (metaId <= 0 || request == null || request.devolverAportes() == null) {
            throw MovimientoException.invalido("Selecciona si deseas conservar o devolver los aportes nuevos netos.");
        }
        String clave = idempotencia.clave(request.claveIdempotencia());
        String hash = idempotencia.hash("cancelacion-meta", metaId, request.devolverAportes());
        var repetida = idempotencia.repetida(usuario, clave, "meta", hash);
        if (repetida.isPresent()) return repetida.get();
        var meta = propia(usuario, metaId);
        if (!"en_progreso".equals(meta.getEstadoMeta())) throw MovimientoException.conflicto("META_NO_ACTIVA",
                "Solo se pueden cancelar metas en progreso.");
        var ahora = MovimientoFinancieroService.ahora();
        var reserva = verificarReserva(usuario, meta, ahora);
        var activos = planes.listarPorMeta(usuario, metaId).stream().filter(p -> "activo".equals(p.estado())).toList();
        if (activos.size() > 1) throw MovimientoException.conflicto("PLANES_ACTIVOS_INCONSISTENTES",
                "La meta tiene más de un plan activo.");
        BigDecimal posterior = null;
        BigDecimal nuevaReserva = reserva.reserva();
        if (request.devolverAportes() && reserva.nuevosNetos().signum() > 0) {
            posterior = validarDevolucion(usuario, meta, finanzas.estado(usuario, ahora), reserva.nuevosNetos());
            // Espacio separado para el registro de la devolución asociada a la cancelación.
            aportes.registrarDevolucion(usuario, metaId, reserva.nuevosNetos(), ahora,
                    "Cancelación de meta con devolución solicitada", idempotencia.hash("cancelacion-meta-aporte", usuario, clave));
            nuevaReserva = reserva.inicial();
        }
        if (!activos.isEmpty()) planes.cambiarEstadoActivo(usuario, activos.getFirst().id(), "finalizado");
        meta.cancelarConReserva(nuevaReserva);
        metas.saveAndFlush(meta);
        verificarReserva(usuario, meta, ahora);
        if (posterior != null) verificarDisponible(usuario, ahora, posterior);
        return idempotencia.confirmar(usuario, clave, "meta", hash, metaId, ahora);
    }

    /** Los fondos retenidos se devuelven a la disponibilidad, nunca directamente a otra meta. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse devolverRetenidos(long usuario, long metaId, DevolverAportesRequest request) {
        finanzas.bloquear(usuario);
        if (request == null || metaId <= 0) throw MovimientoException.invalido("Datos de devolución inválidos.");
        String motivo = MovimientoFinancieroService.texto(request.motivo(), 255);
        String clave = claveAporte(usuario, request.claveIdempotencia());
        var anterior = aportes.buscarPorClave(usuario, clave);
        if (anterior.isPresent()) {
            var a = anterior.get();
            if (a.metaId() != metaId || !"devolucion".equals(a.tipo()) || !Objects.equals(a.motivo(), motivo)
                    || a.origenId() != null || a.cuotaId() != null) {
                throw MovimientoException.conflicto("IDEMPOTENCIA_CONFLICTO", "La clave ya corresponde a otra operación.");
            }
            return new MovimientoConfirmacionResponse(usuario, a.id(), "aporte", true, true);
        }
        var meta = propia(usuario, metaId);
        if (!"cancelada".equals(meta.getEstadoMeta())) throw MovimientoException.conflicto("META_NO_CANCELADA",
                "La devolución de fondos retenidos requiere una meta cancelada.");
        var ahora = MovimientoFinancieroService.ahora();
        var reserva = verificarReserva(usuario, meta, ahora);
        if (reserva.nuevosNetos().signum() == 0) throw MovimientoException.conflicto("SIN_FONDOS_RETENIDOS",
                "No hay aportes nuevos netos para devolver.");
        var posterior = validarDevolucion(usuario, meta, finanzas.estado(usuario, ahora), reserva.nuevosNetos());
        long id = aportes.registrarDevolucion(usuario, metaId, reserva.nuevosNetos(), ahora, motivo, clave);
        meta.aplicarDevolucionValidada(reserva.inicial());
        metas.saveAndFlush(meta);
        verificarReserva(usuario, meta, ahora);
        verificarDisponible(usuario, ahora, posterior);
        return new MovimientoConfirmacionResponse(usuario, id, "aporte", true, false);
    }

    /** Revierte total o parcialmente un aporte normal. El original permanece intacto. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse revertir(long usuario, long aporteId, CorregirAporteRequest request) {
        return corregirTransferencia(usuario, aporteId, request, false);
    }

    /** Corrige una devolución de meta cancelada mediante una nueva transferencia. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse compensarDevolucion(long usuario, long aporteId, CorregirAporteRequest request) {
        return corregirTransferencia(usuario, aporteId, request, true);
    }

    private MovimientoConfirmacionResponse corregirTransferencia(long usuario, long aporteId,
            CorregirAporteRequest request, boolean compensar) {
        finanzas.bloquear(usuario);
        if (request == null || aporteId <= 0) throw MovimientoException.invalido("Datos de corrección inválidos.");
        var monto = ReglasAportes.montoPositivo(MovimientoFinancieroService.monto(request.monto()));
        String motivo = MovimientoFinancieroService.texto(request.motivo(), 255);
        String clave = claveAporte(usuario, request.claveIdempotencia());
        String tipo = compensar ? "compensacion_devolucion" : "reversion_aporte";
        var anterior = aportes.buscarPorClave(usuario, clave);
        if (anterior.isPresent()) {
            var a = anterior.get();
            if (!tipo.equals(a.tipo()) || !Objects.equals(a.origenId(), aporteId)
                    || a.monto().compareTo(monto) != 0 || !Objects.equals(a.motivo(), motivo)) {
                throw MovimientoException.conflicto("IDEMPOTENCIA_CONFLICTO", "La clave ya corresponde a otra operación.");
            }
            return new MovimientoConfirmacionResponse(usuario, a.id(), "aporte", true, true);
        }
        var origen = aportes.buscar(usuario, aporteId).orElseThrow(MovimientoException::noEncontrado);
        if (!(compensar ? "devolucion" : "normal").equals(origen.tipo())) {
            throw MovimientoException.conflicto("ORIGEN_INVALIDO", "El movimiento original no admite esta corrección.");
        }
        var meta = propia(usuario, origen.metaId());
        if (compensar && !"cancelada".equals(meta.getEstadoMeta())) {
            throw MovimientoException.conflicto("META_NO_CANCELADA", "Solo se compensan devoluciones de metas canceladas.");
        }
        var ahora = MovimientoFinancieroService.ahora();
        var reserva = verificarReserva(usuario, meta, ahora);
        var corregido = aportes.montoCorregido(usuario, meta.getId(), origen.id());
        if (monto.compareTo(origen.monto().subtract(corregido)) > 0) {
            throw MovimientoException.conflicto("CORRECCION_SUPERA_ORIGEN", "El importe supera lo que queda por corregir del original.");
        }
        var efectos = ReglasAportes.efectos(tipo, origen.tipo(), monto);
        var nuevaReserva = reserva.reserva().add(efectos.reserva());
        if (reserva.nuevosNetos().add(efectos.nuevosNetos()).signum() < 0) {
            throw MovimientoException.conflicto("SIN_FONDOS_RETENIDOS", "La corrección supera los aportes nuevos netos reservados.");
        }
        validarLimiteCorreccion(meta, nuevaReserva);
        var estado = finanzas.estado(usuario, ahora);
        if (estado.inicial() == null || estado.saldo() == null) {
            throw MovimientoException.conflicto("SALDO_NO_CALCULABLE", "Configura o aclara el disponible antes de corregir transferencias.");
        }
        var efectoOriginal = ReglasAportes.efectoDisponible(estado,
                ReglasAportes.efectos(origen.tipo(), origen.tipoOrigen(), origen.monto()), origen.fecha());
        var esperadoOriginal = compensar ? origen.monto() : origen.monto().negate();
        var efecto = ReglasAportes.efectoDisponible(estado, efectos, ahora);
        if (efectoOriginal == null || efectoOriginal.compareTo(esperadoOriginal) != 0
                || efecto == null || efecto.compareTo(efectos.disponiblePotencial()) != 0
                || aportes.efectoDisponibleMeta(usuario, meta.getId(), estado).compareTo(reserva.nuevosNetos().negate()) != 0) {
            throw MovimientoException.conflicto("CORRECCION_FUERA_CORTE", "No se puede conciliar la corrección con el corte financiero.");
        }
        var posterior = estado.saldo().add(efecto);
        if (efecto.signum() < 0 && posterior.signum() < 0) {
            throw MovimientoException.conflicto("SALDO_INSUFICIENTE", "No hay fondos disponibles suficientes para compensar.");
        }
        if (origen.cuotaId() != null) {
            var cuota = planes.buscarCuota(usuario, origen.cuotaId(), ahora).orElseThrow(MovimientoException::noEncontrado);
            if (cuota.metaId() != meta.getId() || cuota.montoRegistrado().compareTo(monto) < 0
                    || cuota.montoRegistrado().compareTo(cuota.montoEsperado()) > 0) {
                throw MovimientoException.conflicto("CUOTA_INCONSISTENTE", "La corrección no coincide con el cumplimiento registrado.");
            }
        }
        long id = aportes.registrarCorreccion(usuario, meta.getId(), tipo, monto, ahora, motivo,
                clave, origen.id(), origen.cuotaId());
        if (origen.cuotaId() != null) planes.corregirCumplimientoCuota(usuario, origen.cuotaId(), ahora);
        meta.aplicarCorreccionValidada(nuevaReserva);
        metas.saveAndFlush(meta);
        if ("cumplida".equals(meta.getEstadoMeta())) planes.cumplirActivoPorMeta(usuario, meta.getId());
        verificarReserva(usuario, meta, ahora);
        verificarDisponible(usuario, ahora, posterior);
        alertas.evaluarProgreso(usuario, meta.getId());
        return new MovimientoConfirmacionResponse(usuario, id, "aporte", true, false);
    }

    private static void validarLimiteCorreccion(MetaAhorro meta, BigDecimal reserva) {
        if (meta.getMontoObjetivo() == null || meta.getMontoObjetivo().signum() <= 0 || reserva.signum() < 0
                || reserva.compareTo(new BigDecimal("9999999999.99")) > 0
                || (reserva.compareTo(meta.getMontoObjetivo()) > 0 && reserva.compareTo(meta.getMontoActual()) > 0)) {
            throw MovimientoException.conflicto("RESERVA_INVALIDA", "La corrección excede los límites de la reserva.");
        }
    }

    /** Ajusta exclusivamente el ahorro declarado, incluso si la declaración original fue cero.
     * No es transferencia, no cambia el corte ni el saldo inicial disponible. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse ajustarAhorroInicial(long usuario, long metaId, AjustarAhorroInicialRequest request) {
        finanzas.bloquear(usuario);
        if (request == null || metaId <= 0 || !("aumento".equals(request.operacion()) || "disminucion".equals(request.operacion()))) {
            throw MovimientoException.invalido("Selecciona un aumento o disminución del ahorro inicial.");
        }
        var monto = ReglasAportes.montoPositivo(MovimientoFinancieroService.monto(request.monto()));
        String motivo = MovimientoFinancieroService.texto(request.motivo(), 255);
        String clave = claveAporte(usuario, request.claveIdempotencia());
        String tipo = "ajuste_inicial_" + request.operacion();
        var anterior = aportes.buscarPorClave(usuario, clave);
        if (anterior.isPresent()) {
            var a = anterior.get();
            if (a.metaId() != metaId || !tipo.equals(a.tipo()) || a.monto().compareTo(monto) != 0
                    || !Objects.equals(a.motivo(), motivo)) {
                throw MovimientoException.conflicto("IDEMPOTENCIA_CONFLICTO", "La clave ya corresponde a otra operación.");
            }
            return new MovimientoConfirmacionResponse(usuario, a.id(), "aporte", true, true);
        }
        var meta = propia(usuario, metaId);
        var ahora = MovimientoFinancieroService.ahora();
        var reserva = verificarReserva(usuario, meta, ahora);
        var efectos = ReglasAportes.efectos(tipo, null, monto);
        if (reserva.inicial().add(efectos.inicial()).signum() < 0) {
            throw MovimientoException.conflicto("AJUSTE_SUPERA_INICIAL", "La disminución supera el ahorro inicial vigente.");
        }
        var nuevaReserva = reserva.reserva().add(efectos.reserva());
        validarLimiteCorreccion(meta, nuevaReserva);
        var antes = finanzas.estado(usuario, ahora).saldo();
        long id = aportes.registrarCorreccion(usuario, metaId, tipo, monto, ahora, motivo, clave,
                aportes.origenInicial(usuario, metaId).orElse(null), null);
        meta.aplicarCorreccionValidada(nuevaReserva);
        metas.saveAndFlush(meta);
        if ("cumplida".equals(meta.getEstadoMeta())) planes.cumplirActivoPorMeta(usuario, metaId);
        verificarReserva(usuario, meta, ahora);
        var despues = finanzas.estado(usuario, ahora).saldo();
        if (antes == null ? despues != null : despues == null || antes.compareTo(despues) != 0) {
            throw new IllegalStateException("El ajuste de ahorro inicial alteró el disponible");
        }
        alertas.evaluarProgreso(usuario, meta.getId());
        return new MovimientoConfirmacionResponse(usuario, id, "aporte", true, false);
    }
}
