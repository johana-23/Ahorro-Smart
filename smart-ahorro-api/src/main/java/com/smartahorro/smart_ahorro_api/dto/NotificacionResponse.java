package com.smartahorro.smart_ahorro_api.dto;

import java.time.LocalDateTime;

public record NotificacionResponse(long usuarioId, long id, String mensaje,
        String tipoNotificacion, LocalDateTime fechaEnvio, String estado) {}
