package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertasAhorroService {
    private final MetaAhorroRepository metas;
    private final PlanAhorroRepository planes;
    private final NotificacionService avisos;
    private final MovimientoFinancieroService finanzas;

    public AlertasAhorroService(MetaAhorroRepository metas, PlanAhorroRepository planes,
            NotificacionService avisos, MovimientoFinancieroService finanzas) {
        this.metas = metas; this.planes = planes; this.avisos = avisos; this.finanzas = finanzas;
    }

    /** Invocar después de persistir y validar la meta, en la misma transacción financiera.
     * La comparación exacta impide emitir hitos por redondeo de la presentación. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void evaluarProgreso(long usuario, long metaId) {
        finanzas.bloquear(usuario);
        var meta = metas.findByIdAndUsuarioId(metaId, usuario).orElseThrow(
                com.smartahorro.smart_ahorro_api.exception.MovimientoException::noEncontrado);
        if (!("en_progreso".equals(meta.getEstadoMeta()) || "cumplida".equals(meta.getEstadoMeta()))
                || meta.getMontoObjetivo() == null || meta.getMontoObjetivo().signum() <= 0
                || meta.getMontoActual() == null || meta.getMontoActual().signum() < 0) return;
        for (int hito : new int[]{25, 50, 75, 100}) {
            if (!alcanzado(meta, hito)) continue;
            String tipo = hito == 100 ? "meta_alcanzada" : "progreso";
            String mensaje = hito == 100
                    ? "¡Alcanzaste el objetivo de tu meta " + meta.getNombreMeta() + "!"
                    : "Alcanzaste el hito del " + hito + " % de tu meta " + meta.getNombreMeta() + ".";
            avisos.registrarEvento(usuario, tipo, mensaje, "meta:" + metaId + ":" + hito);
        }
    }

    private static boolean alcanzado(MetaAhorro meta, int hito) {
        return meta.getMontoActual().multiply(BigDecimal.valueOf(100))
                .compareTo(meta.getMontoObjetivo().multiply(BigDecimal.valueOf(hito))) >= 0;
    }

    /** Entrada para el programador de T04. No genera alertas de planes históricos.
     * Solo notifica pendientes actuales: no reconstruye incumplimientos ya subsanados.
     * El mensaje conserva el estado observado en la primera detección. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void evaluarIncumplimientos(long usuario) {
        finanzas.bloquear(usuario);
        var ahora = MovimientoFinancieroService.ahora();
        for (var cuota : planes.cuotasVencidasActivas(usuario, ahora)) {
            var meta = metas.findByIdAndUsuarioId(cuota.metaId(), usuario).orElseThrow(
                    com.smartahorro.smart_ahorro_api.exception.MovimientoException::noEncontrado);
            String mensaje = "Cuota vencida de la meta " + meta.getNombreMeta() + " (" + cuota.fecha()
                    + "). Esperado: COP " + cuota.montoEsperado().toPlainString()
                    + "; registrado: COP " + cuota.montoRegistrado().toPlainString()
                    + "; pendiente: COP " + cuota.montoPendiente().toPlainString()
                    + ". Revisa o ajusta tu plan de ahorro.";
            avisos.registrarEvento(usuario, "alerta", mensaje, "cuota:" + cuota.id() + ":incumplimiento");
        }
    }
}
