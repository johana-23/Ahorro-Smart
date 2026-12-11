package com.smartahorro.smart_ahorro_api.security;

/** Identificadores reservados por las reglas RN-031, RN-033 y RN-036. */
public enum RolBase {
    ADMINISTRADOR,
    USUARIO;

    public String codigo() { return name(); }
}
