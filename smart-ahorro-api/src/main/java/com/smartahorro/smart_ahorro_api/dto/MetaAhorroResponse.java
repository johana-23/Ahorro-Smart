package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Datos de consulta; no expone la ruta interna de una imagen. */
public record MetaAhorroResponse(long usuarioId, long id, String nombreMeta,
        String montoActual, String montoObjetivo, String montoPendiente,
        LocalDate fechaInicio, Integer plazoMeses, LocalDate fechaLimite,
        String estadoMeta, BigDecimal progreso, boolean tieneImagen) {}
