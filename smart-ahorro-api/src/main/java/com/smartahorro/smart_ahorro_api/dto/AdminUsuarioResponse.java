package com.smartahorro.smart_ahorro_api.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Nunca serializa la entidad User, su hash ni los tokens. */
public record AdminUsuarioResponse(long id, String nombre, String email, boolean activo,
        LocalDateTime fechaAlta, List<RolAsignado> roles) {
    public record RolAsignado(long id, String codigo, String nombre, boolean activo) {}
}
