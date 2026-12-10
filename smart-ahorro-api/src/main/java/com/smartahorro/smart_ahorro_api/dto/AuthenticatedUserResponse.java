package com.smartahorro.smart_ahorro_api.dto;

import java.util.List;

public record AuthenticatedUserResponse(long userId, String nombre, String email, boolean activo,
        List<RolIdentidad> roles, List<String> permisos) {
    public record RolIdentidad(String codigo, String nombre) {}
}
