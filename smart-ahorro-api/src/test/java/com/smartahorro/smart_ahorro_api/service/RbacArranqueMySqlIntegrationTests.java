package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.Permiso;
import com.smartahorro.smart_ahorro_api.repository.PermisoRepository;
import com.smartahorro.smart_ahorro_api.repository.RolPermisoRepository;
import com.smartahorro.smart_ahorro_api.repository.RolRepository;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;

/** Comprobacion de arranque y semillas, exclusivamente lectura en la BD RBAC de pruebas. */
@SpringBootTest
class RbacArranqueMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RolRepository roles;
    @Autowired PermisoRepository catalogo;
    @Autowired RolPermisoRepository permisos;

    @BeforeEach
    void verificarDestino() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    @Test
    void esquemaYCatalogoCoinciden() {
        assertEquals(26L, jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.TABLES
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE'
                """, Long.class).longValue());
        Set<String> esperados = Arrays.stream(PermisoCodigo.values())
                .map(PermisoCodigo::codigo).collect(Collectors.toSet());
        var registros = catalogo.findAllByOrderByModuloAscCodigoAsc();
        assertEquals(23, registros.size());
        assertEquals(esperados, registros.stream().map(Permiso::getCodigo).collect(Collectors.toSet()));
    }

    @Test
    void rolesProtegidosYPermisosCoinciden() {
        comprobarRol("ADMINISTRADOR", "ADM_", 10);
        comprobarRol("USUARIO", "FIN_", 13);
        assertTrue(permisos.buscarPermisosEfectivos(-1L).isEmpty());
    }

    private void comprobarRol(String codigo, String prefijo, int cantidad) {
        var rol = roles.findByCodigo(codigo).orElseThrow();
        assertTrue(rol.isActivo());
        assertTrue(rol.isProtegido());
        var ids = permisos.findAllById_RolId(rol.getId()).stream()
                .map(v -> v.getId().getPermisoId()).collect(Collectors.toSet());
        assertEquals(cantidad, ids.size());
        Set<String> esperados = Arrays.stream(PermisoCodigo.values()).map(PermisoCodigo::codigo)
                .filter(c -> c.startsWith(prefijo)).collect(Collectors.toSet());
        assertEquals(esperados, catalogo.findAllById(ids).stream()
                .map(Permiso::getCodigo).collect(Collectors.toSet()));
    }
}
