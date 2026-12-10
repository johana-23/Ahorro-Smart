package com.smartahorro.smart_ahorro_api.security;

/** Codigos de operaciones reconocidas por el backend; roles y asignaciones son dinamicos. */
public enum PermisoCodigo {
    FIN_DASHBOARD,
    FIN_PERFIL,
    FIN_SALDO,
    FIN_INGRESOS,
    FIN_GASTOS,
    FIN_METAS,
    FIN_PLANES,
    FIN_APORTES,
    FIN_SIMULACIONES,
    FIN_NOTIFICACIONES,
    FIN_ANALISIS,
    FIN_HISTORIAL,
    FIN_REPORTES,
    ADM_ESTADISTICAS,
    ADM_USUARIOS_LEER,
    ADM_USUARIOS_ESTADO,
    ADM_ROLES_LEER,
    ADM_ROLES_GESTIONAR,
    ADM_PERMISOS_LEER,
    ADM_PERMISOS_GESTIONAR,
    ADM_ASIGNAR_ROLES,
    ADM_CATEGORIAS,
    ADM_AUDITORIA;

    public String codigo() { return name(); }
}
