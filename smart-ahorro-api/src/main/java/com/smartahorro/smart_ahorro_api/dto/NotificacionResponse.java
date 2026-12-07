package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.entity.Notificacion;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record NotificacionResponse(Long id, Long metaId, String tipo, String titulo, String mensaje,
        BigDecimal montoAhorrado, Integer diasEmpleados, String estadoCumplimiento,
        boolean leida, LocalDateTime fechaCreacion) {

    public static NotificacionResponse desde(Notificacion n) {
        return new NotificacionResponse(n.getId(), n.getMetaId(), n.getTipo(), n.getTitulo(), n.getMensaje(),
                n.getMontoAhorrado(), n.getDiasEmpleados(), n.getEstadoCumplimiento(),
                n.isLeida(), n.getFechaCreacion());
    }
}
