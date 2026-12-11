package com.smartahorro.smart_ahorro_api.security;

import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import static org.springframework.http.HttpMethod.*;
import static com.smartahorro.smart_ahorro_api.security.PermisoCodigo.*;

/** Inventario explicito. Cada operacion nueva debe recibir una regla antes de exponerse. */
public final class PoliticaRutas {
    private PoliticaRutas() {}

    public record Regla(PermisoCodigo permiso, HttpMethod metodo, String ruta) {
        public PathPatternRequestMatcher matcher() {
            return PathPatternRequestMatcher.withDefaults().matcher(metodo, ruta);
        }
    }

    private static Regla regla(PermisoCodigo permiso, HttpMethod metodo, String ruta) {
        return new Regla(permiso, metodo, "/api/v1" + ruta);
    }

    public static final List<Regla> REGLAS = List.of(
            regla(FIN_DASHBOARD, GET, "/dashboard"),
            regla(FIN_PERFIL, GET, "/perfil"),
            regla(FIN_PERFIL, POST, "/perfil"),
            regla(FIN_SALDO, GET, "/saldo-inicial"),
            regla(FIN_SALDO, GET, "/saldo-inicial/ajustes"),
            regla(FIN_SALDO, POST, "/saldo-inicial"),
            regla(FIN_SALDO, POST, "/saldo-inicial/ajustes"),
            regla(FIN_INGRESOS, GET, "/ingresos"),
            regla(FIN_INGRESOS, GET, "/ingresos/{id}"),
            regla(FIN_INGRESOS, POST, "/ingresos"),
            regla(FIN_INGRESOS, PUT, "/ingresos/{id}"),
            regla(FIN_INGRESOS, DELETE, "/ingresos/{id}"),
            regla(FIN_GASTOS, GET, "/gastos"),
            regla(FIN_GASTOS, GET, "/gastos/{id}"),
            regla(FIN_GASTOS, GET, "/categorias"),
            regla(FIN_GASTOS, POST, "/gastos"),
            regla(FIN_GASTOS, PUT, "/gastos/{id}"),
            regla(FIN_GASTOS, DELETE, "/gastos/{id}"),
            regla(FIN_METAS, GET, "/metas"),
            regla(FIN_METAS, GET, "/metas/{id}"),
            regla(FIN_METAS, GET, "/metas/{id}/imagen"),
            regla(FIN_METAS, POST, "/metas"),
            regla(FIN_METAS, POST, "/metas/{id}/imagen"),
            regla(FIN_METAS, PUT, "/metas/{id}"),
            regla(FIN_PLANES, GET, "/metas/{id}/planes"),
            regla(FIN_PLANES, GET, "/planes/{id}/aportes-programados"),
            regla(FIN_PLANES, POST, "/metas/{id}/planes"),
            regla(FIN_PLANES, POST, "/metas/{id}/planes/propuesta"),
            regla(FIN_PLANES, POST, "/planes/{id}/pausa"),
            regla(FIN_PLANES, POST, "/planes/{id}/finalizacion"),
            regla(FIN_APORTES, GET, "/metas/{id}/aportes"),
            regla(FIN_APORTES, POST, "/metas/{id}/aportes"),
            regla(FIN_APORTES, POST, "/metas/{id}/cancelacion"),
            regla(FIN_APORTES, POST, "/metas/{id}/devoluciones"),
            regla(FIN_APORTES, POST, "/metas/{id}/aportes/{aporte}/reversion"),
            regla(FIN_APORTES, POST, "/metas/{id}/aportes/{aporte}/compensacion"),
            regla(FIN_APORTES, POST, "/metas/{id}/ajustes-ahorro-inicial"),
            regla(FIN_SIMULACIONES, GET, "/metas/{id}/simulacion"),
            regla(FIN_SIMULACIONES, POST, "/metas/{id}/simulacion"),
            regla(FIN_NOTIFICACIONES, GET, "/notificaciones"),
            regla(FIN_NOTIFICACIONES, GET, "/notificaciones/no-leidas"),
            regla(FIN_NOTIFICACIONES, GET, "/notificaciones/preferencias"),
            regla(FIN_NOTIFICACIONES, POST, "/notificaciones/{id}/leida"),
            regla(FIN_NOTIFICACIONES, PUT, "/notificaciones/preferencias"),
            regla(FIN_ANALISIS, GET, "/analisis-financiero"),
            regla(FIN_HISTORIAL, GET, "/historial"),
            regla(FIN_HISTORIAL, GET, "/historial/exportacion"),
            regla(FIN_REPORTES, GET, "/reportes"),
            regla(FIN_REPORTES, GET, "/reportes/exportacion"),
            regla(ADM_USUARIOS_LEER, GET, "/admin/usuarios"),
            regla(ADM_USUARIOS_LEER, GET, "/admin/usuarios/{id}"),
            regla(ADM_USUARIOS_ESTADO, PATCH, "/admin/usuarios/{id}/estado"),
            regla(ADM_ROLES_LEER, GET, "/admin/roles"),
            regla(ADM_ROLES_LEER, GET, "/admin/roles/{id}"),
            regla(ADM_ROLES_GESTIONAR, POST, "/admin/roles"),
            regla(ADM_ROLES_GESTIONAR, PATCH, "/admin/roles/{id}"),
            regla(ADM_PERMISOS_LEER, GET, "/admin/permisos"),
            regla(ADM_PERMISOS_GESTIONAR, PUT, "/admin/roles/{id}/permisos"),
            regla(ADM_ASIGNAR_ROLES, PUT, "/admin/usuarios/{id}/roles"),
            regla(ADM_AUDITORIA, GET, "/admin/auditoria"),
            regla(ADM_CATEGORIAS, GET, "/admin/categorias"),
            regla(ADM_CATEGORIAS, POST, "/admin/categorias"),
            regla(ADM_CATEGORIAS, PATCH, "/admin/categorias/{id}"),
            regla(ADM_ESTADISTICAS, GET, "/admin/estadisticas")
    );
}
