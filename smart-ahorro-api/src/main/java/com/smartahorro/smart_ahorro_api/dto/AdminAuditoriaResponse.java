package com.smartahorro.smart_ahorro_api.dto;

import java.time.LocalDateTime;
import java.util.Map;

/** Solo informacion registrada en la bitacora administrativa, sin cargar entidades de usuario. */
public record AdminAuditoriaResponse(Long id, Long actorId, String accion, String objetivoTipo,
        Long objetivoId, Map<String, Object> antes, Map<String, Object> despues, String motivo,
        LocalDateTime fecha, String origen, String resultado) {}
