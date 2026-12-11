package com.smartahorro.smart_ahorro_api.security;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.HttpMethod.*;
import static com.smartahorro.smart_ahorro_api.security.PermisoCodigo.*;

class PoliticaRutasTests {
    private List<PermisoCodigo> permisos(HttpMethod metodo, String ruta) {
        var request = new MockHttpServletRequest(metodo.name(), ruta);
        return PoliticaRutas.REGLAS.stream().filter(r -> r.matcher().matches(request))
                .map(PoliticaRutas.Regla::permiso).toList();
    }

    @Test void cadaOperacionTieneUnaSolaRegla() {
        assertEquals(64, PoliticaRutas.REGLAS.size());
        for (var regla : PoliticaRutas.REGLAS) {
            String ruta = regla.ruta().replace("{id}", "7").replace("{aporte}", "19");
            assertEquals(List.of(regla.permiso()), permisos(regla.metodo(), ruta), ruta);
        }
        assertEquals(23L, PoliticaRutas.REGLAS.stream().map(PoliticaRutas.Regla::permiso).distinct().count());
    }

    @Test void metasPlanesAportesYSimulacionesTienenPermisosDistintos() {
        assertEquals(List.of(FIN_METAS), permisos(GET, "/api/v1/metas/7"));
        assertEquals(List.of(FIN_PLANES), permisos(POST, "/api/v1/metas/7/planes/propuesta"));
        assertEquals(List.of(FIN_APORTES), permisos(POST, "/api/v1/metas/7/aportes/19/reversion"));
        assertEquals(List.of(FIN_SIMULACIONES), permisos(GET, "/api/v1/metas/7/simulacion"));
    }

    @Test void operacionesNoInventariadasNoCoincidenConReglas() {
        assertTrue(permisos(DELETE, "/api/v1/metas/7").isEmpty());
        assertTrue(permisos(POST, "/api/v1/categorias").isEmpty());
        assertTrue(permisos(DELETE, "/api/v1/admin/usuarios/7").isEmpty());
        assertTrue(permisos(DELETE, "/api/v1/admin/roles/7").isEmpty());
        assertTrue(permisos(GET, "/api/v1/metas/7/operacion-nueva").isEmpty());
    }

    @Test void lecturaYEstadoAdministrativoSonPermisosDistintos() {
        assertEquals(List.of(ADM_USUARIOS_LEER), permisos(GET, "/api/v1/admin/usuarios"));
        assertEquals(List.of(ADM_USUARIOS_LEER), permisos(GET, "/api/v1/admin/usuarios/7"));
        assertEquals(List.of(ADM_USUARIOS_ESTADO), permisos(PATCH, "/api/v1/admin/usuarios/7/estado"));
    }

    @Test void gestionRolesPermisosYAsignacionesSeparadas() {
        assertEquals(List.of(ADM_ROLES_LEER), permisos(GET, "/api/v1/admin/roles"));
        assertEquals(List.of(ADM_ROLES_LEER), permisos(GET, "/api/v1/admin/roles/7"));
        assertEquals(List.of(ADM_ROLES_GESTIONAR), permisos(POST, "/api/v1/admin/roles"));
        assertEquals(List.of(ADM_ROLES_GESTIONAR), permisos(PATCH, "/api/v1/admin/roles/7"));
        assertEquals(List.of(ADM_PERMISOS_LEER), permisos(GET, "/api/v1/admin/permisos"));
        assertEquals(List.of(ADM_PERMISOS_GESTIONAR), permisos(PUT, "/api/v1/admin/roles/7/permisos"));
        assertEquals(List.of(ADM_ASIGNAR_ROLES), permisos(PUT, "/api/v1/admin/usuarios/7/roles"));
    }

    @Test void auditoriaSoloLecturaConPermisoPropio() {
        assertEquals(List.of(ADM_AUDITORIA), permisos(GET, "/api/v1/admin/auditoria"));
        for (var metodo : List.of(POST, PUT, PATCH, DELETE)) {
            assertTrue(permisos(metodo, "/api/v1/admin/auditoria").isEmpty());
            assertTrue(permisos(metodo, "/api/v1/admin/auditoria/7").isEmpty());
        }
    }

    @Test void categoriasAdministrativasTienenPermisoPropioSinBorrado() {
        assertEquals(List.of(ADM_CATEGORIAS), permisos(GET, "/api/v1/admin/categorias"));
        assertEquals(List.of(ADM_CATEGORIAS), permisos(POST, "/api/v1/admin/categorias"));
        assertEquals(List.of(ADM_CATEGORIAS), permisos(PATCH, "/api/v1/admin/categorias/7"));
        assertTrue(permisos(DELETE, "/api/v1/admin/categorias/7").isEmpty());
    }

    @Test void catalogoYExportacionesNoAmplianPermisos() {
        assertEquals(List.of(FIN_GASTOS), permisos(GET, "/api/v1/categorias"));
        assertEquals(List.of(FIN_REPORTES), permisos(GET, "/api/v1/reportes/exportacion"));
        assertEquals(List.of(FIN_HISTORIAL), permisos(GET, "/api/v1/historial/exportacion"));
    }

    @Test void estadisticasSoloLecturaConPermisoPropio() {
        assertEquals(List.of(ADM_ESTADISTICAS), permisos(GET, "/api/v1/admin/estadisticas"));
        for (var metodo : List.of(POST, PUT, PATCH, DELETE)) {
            assertTrue(permisos(metodo, "/api/v1/admin/estadisticas").isEmpty());
        }
        assertTrue(permisos(GET, "/api/v1/admin/estadisticas/7").isEmpty());
    }
}
