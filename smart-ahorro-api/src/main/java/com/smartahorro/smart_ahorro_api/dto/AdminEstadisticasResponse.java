package com.smartahorro.smart_ahorro_api.dto;

/** Solo conteos generales, sin identificadores ni datos financieros. */
public record AdminEstadisticasResponse(
        long usuariosTotal, long usuariosActivos, long usuariosInactivos,
        long rolesTotal, long rolesActivos, long rolesInactivos) {
}
