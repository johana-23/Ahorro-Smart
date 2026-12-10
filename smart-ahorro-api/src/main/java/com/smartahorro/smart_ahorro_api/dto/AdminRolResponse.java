package com.smartahorro.smart_ahorro_api.dto;

import java.util.List;

public record AdminRolResponse(long id, String codigo, String nombre, String descripcion,
        boolean activo, boolean protegido, List<AdminPermisoResponse> permisos) {}
