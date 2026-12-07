package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.service.NotificacionService.NuevaNotificacion;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProgresoMetaService {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    private final NotificacionService notificaciones;

    public ProgresoMetaService(NotificacionService notificaciones) {
        this.notificaciones = notificaciones;
    }

    /**
     * Llamar DESPUÉS de guardar un aporte y actualizar el monto de la meta (PBI-U08).
     * Genera la notificación de hito (25/50/75 %) o de meta alcanzada, sin duplicar.
     * @return true si se creó una notificación nueva.
     */
    @Transactional
    public boolean evaluar(MetaAhorro meta) {
        if (meta == null || meta.getId() == null || meta.getUsuarioId() == null) {
            return false;
        }
        BigDecimal actual = meta.getMontoActual() != null ? meta.getMontoActual() : BigDecimal.ZERO;
        BigDecimal objetivo = meta.getMontoObjetivo() != null ? meta.getMontoObjetivo() : BigDecimal.ZERO;

        if (ReglasProgreso.metaAlcanzada(actual, objetivo)) {
            return notificaciones.registrar(metaAlcanzada(meta, actual));
        }
        Integer hito = ReglasProgreso.hitoAlcanzado(actual, objetivo);
        return hito != null && notificaciones.registrar(progreso(meta, actual, hito));
    }

    private NuevaNotificacion progreso(MetaAhorro meta, BigDecimal actual, int hito) {
        return new NuevaNotificacion(meta.getUsuarioId(), meta.getId(), NotificacionService.TIPO_PROGRESO,
                "PROGRESO_" + hito + ":" + meta.getId(),
                "Llegaste al " + hito + " % de tu meta",
                "Ya llevas " + hito + " % de \"" + meta.getNombreMeta() + "\" (" + pesos(actual) + " de "
                        + pesos(meta.getMontoObjetivo()) + "). ¡Sigue así!",
                actual, null, null);
    }

    private NuevaNotificacion metaAlcanzada(MetaAhorro meta, BigDecimal actual) {
        LocalDate hoy = LocalDate.now(BOGOTA);
        int dias = (int) ReglasProgreso.diasEmpleados(meta.getFechaInicio(), hoy);
        String estado = ReglasProgreso.estadoCumplimiento(meta.getFechaLimite(), hoy);
        String textoEstado = switch (estado) {
            case "A_TIEMPO" -> "cumplida a tiempo";
            case "CON_RETRASO" -> "cumplida con retraso";
            default -> "cumplida";
        };
        return new NuevaNotificacion(meta.getUsuarioId(), meta.getId(), NotificacionService.TIPO_META_ALCANZADA,
                "META_ALCANZADA:" + meta.getId(),
                "¡Meta alcanzada!",
                "Completaste \"" + meta.getNombreMeta() + "\": ahorraste " + pesos(actual) + " en " + dias
                        + " día(s). Meta " + textoEstado + ".",
                actual, dias, estado);
    }

    private static String pesos(BigDecimal valor) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-CO"));
        f.setMaximumFractionDigits(2);
        return "$" + f.format(valor != null ? valor : BigDecimal.ZERO);
    }
}
