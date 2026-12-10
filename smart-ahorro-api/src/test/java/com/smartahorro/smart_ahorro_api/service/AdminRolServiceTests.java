package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.entity.*;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminRolServiceTests {
    private final RolRepository roles = mock(RolRepository.class);
    private final PermisoRepository catalogo = mock(PermisoRepository.class);
    private final RolPermisoRepository permisos = mock(RolPermisoRepository.class);
    private final UsuarioRolRepository asignaciones = mock(UsuarioRolRepository.class);
    private final SeguridadAdministrativa seguridad = mock(SeguridadAdministrativa.class);
    private final AuditoriaAccesoRepository auditoria = mock(AuditoriaAccesoRepository.class);
    private final AdminRolService servicio = new AdminRolService(roles, catalogo, permisos, asignaciones, seguridad, auditoria);
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 9, 12, 0);
    private static final String JTI = "sesion-simulada";
    private User usuario(long id) {
        User u = new User("Ejemplo", "ejemplo@example.invalid", "hash-simulado");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }
    private Rol rol(long id, String codigo, boolean activo, boolean protegido) {
        Rol r = new Rol(codigo, codigo, null, FECHA);
        ReflectionTestUtils.setField(r, "id", id);
        ReflectionTestUtils.setField(r, "protegido", protegido);
        ReflectionTestUtils.setField(r, "activo", activo);
        when(roles.findById(id)).thenReturn(Optional.of(r));
        return r;
    }
    private Permiso permiso(long id, String codigo) {
        Permiso p = mock(Permiso.class);
        when(p.getId()).thenReturn(id);
        when(p.getCodigo()).thenReturn(codigo);
        return p;
    }
    private void autorizar(PermisoCodigo permiso, long objetivo, boolean admin, String... otros) {
        Set<String> efectivos = new HashSet<>(Arrays.asList(otros));
        efectivos.add(permiso.codigo());
        when(seguridad.bloquearYAutorizar(7L, JTI, objetivo, permiso))
                .thenReturn(new SeguridadAdministrativa.Contexto(usuario(7), usuario(objetivo), efectivos, admin));
    }
    private void vinculo(long rolId, Permiso p) {
        Long permisoId = p.getId();
        when(permisos.findAllById_RolId(rolId)).thenReturn(List.of(new RolPermiso(rolId, permisoId)));
        when(catalogo.findAllById(Set.of(permisoId))).thenReturn(List.of(p));
    }
    @Test void crearRolPersonalizadoSinPermisosAudita() {
        autorizar(PermisoCodigo.ADM_ROLES_GESTIONAR, 7, true);
        when(roles.save(any(Rol.class))).thenAnswer(inv -> {
            Rol r = inv.getArgument(0); ReflectionTestUtils.setField(r, "id", 10L); return r;
        });
        var resultado = servicio.crear(7, JTI, new AdminRolCrearRequest("CONSULTOR", "Consultor", null, "Alta"));
        assertEquals("CONSULTOR", resultado.codigo());
        assertFalse(resultado.protegido());
        assertTrue(resultado.permisos().isEmpty());
        verify(auditoria).save(any(AuditoriaAcceso.class));
    }
    @Test void codigoReservadoNoSeCrea() {
        autorizar(PermisoCodigo.ADM_ROLES_GESTIONAR, 7, true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(AdministracionException.class, () -> servicio.crear(7, JTI,
                new AdminRolCrearRequest("ADMINISTRADOR", "Administrador", null, "Alta"))).status());
        verify(roles, never()).save(any()); verifyNoInteractions(auditoria);
    }
    @Test void rolBaseNoSeEdita() {
        autorizar(PermisoCodigo.ADM_ROLES_GESTIONAR, 7, true);
        rol(2, "USUARIO", true, true);
        assertEquals("ROL_PROTEGIDO", assertThrows(AdministracionException.class, () -> servicio.editar(7, JTI, 2,
                new AdminRolEditarRequest("Otro", null, false, "Cambio"))).codigo());
        verifyNoInteractions(auditoria);
    }
    @Test void desactivarRolPersonalizadoConservaVinculos() {
        autorizar(PermisoCodigo.ADM_ROLES_GESTIONAR, 7, true, "ADM_ESTADISTICAS");
        Rol r = rol(10, "CONSULTOR", true, false);
        vinculo(10, permiso(5, "ADM_ESTADISTICAS"));
        var resultado = servicio.editar(7, JTI, 10, new AdminRolEditarRequest(null, null, false, "Pausa"));
        assertFalse(resultado.activo()); assertFalse(r.isActivo());
        verify(asignaciones, never()).deleteById(any()); verify(permisos, never()).deleteById(any());
        verify(auditoria).save(any(AuditoriaAcceso.class));
    }
    @Test void cambiarPermisosPropiosRechazado() {
        autorizar(PermisoCodigo.ADM_PERMISOS_GESTIONAR, 7, true, "ADM_ESTADISTICAS");
        rol(10, "CONSULTOR", true, false);
        Permiso nuevo = permiso(5, "ADM_ESTADISTICAS");
        when(catalogo.findAllById(Set.of(5L))).thenReturn(List.of(nuevo));
        when(asignaciones.existsById(new UsuarioRolId(7L, 10L))).thenReturn(true);
        assertEquals("AUTO_MODIFICACION", assertThrows(AdministracionException.class, () -> servicio.cambiarPermisos(7, JTI, 10,
                new AdminRolPermisosRequest(List.of(5L), "Cambio"))).codigo());
        verify(permisos, never()).save(any()); verifyNoInteractions(auditoria);
    }
    @Test void noDelegaPermisosQueNoPosee() {
        autorizar(PermisoCodigo.ADM_PERMISOS_GESTIONAR, 7, true);
        rol(10, "CONSULTOR", true, false);
        Permiso nuevo = permiso(5, "FIN_DASHBOARD");
        when(catalogo.findAllById(Set.of(5L))).thenReturn(List.of(nuevo));
        assertEquals("DELEGACION_INSUFICIENTE", assertThrows(AdministracionException.class, () -> servicio.cambiarPermisos(7, JTI, 10,
                new AdminRolPermisosRequest(List.of(5L), "Cambio"))).codigo());
        verify(permisos, never()).save(any()); verifyNoInteractions(auditoria);
    }
    @Test void permisoNoReconocidoNoSeDelegaAunqueExistaEnCatalogo() {
        autorizar(PermisoCodigo.ADM_PERMISOS_GESTIONAR, 7, true, "DESCONOCIDO");
        rol(10, "CONSULTOR", true, false);
        Permiso nuevo = permiso(5, "DESCONOCIDO");
        when(catalogo.findAllById(Set.of(5L))).thenReturn(List.of(nuevo));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(AdministracionException.class, () -> servicio.cambiarPermisos(7, JTI, 10,
                new AdminRolPermisosRequest(List.of(5L), "Cambio"))).status());
        verify(permisos, never()).save(any());
    }
    @Test void reemplazarPermisosRegistraSoloDiferencias() {
        autorizar(PermisoCodigo.ADM_PERMISOS_GESTIONAR, 7, true, "ADM_ESTADISTICAS", "ADM_AUDITORIA");
        rol(10, "CONSULTOR", true, false);
        vinculo(10, permiso(5, "ADM_ESTADISTICAS"));
        Permiso nuevo = permiso(6, "ADM_AUDITORIA");
        when(catalogo.findAllById(Set.of(6L))).thenReturn(List.of(nuevo));
        var resultado = servicio.cambiarPermisos(7, JTI, 10, new AdminRolPermisosRequest(List.of(6L), "Cambio"));
        assertEquals("ADM_AUDITORIA", resultado.permisos().getFirst().codigo());
        verify(permisos).deleteById(new RolPermisoId(10L, 5L));
        verify(permisos).save(argThat(v -> v.getId().equals(new RolPermisoId(10L, 6L))));
        var evento = ArgumentCaptor.forClass(AuditoriaAcceso.class);
        verify(auditoria).save(evento.capture());
        assertEquals(Map.of("permisoIds", List.of(5L)), evento.getValue().getAntes());
        assertEquals(Map.of("permisoIds", List.of(6L)), evento.getValue().getDespues());
    }
    @Test void idsDuplicadosRechazadosAntesDeMutar() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(AdministracionException.class, () -> servicio.cambiarPermisos(7, JTI, 10,
                new AdminRolPermisosRequest(List.of(5L, 5L), "Cambio"))).status());
        verifyNoInteractions(seguridad, auditoria, permisos);
    }
    @Test void noPermiteAutoasignacion() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 7, true);
        assertEquals("AUTO_MODIFICACION", assertThrows(AdministracionException.class, () -> servicio.cambiarRoles(7, JTI, 7,
                new AdminUsuarioRolesRequest(List.of(1L), "Cambio"))).codigo());
        verifyNoInteractions(auditoria, asignaciones);
    }
    @Test void rolInactivoNoSeAsigna() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 9, true);
        rol(10, "CONSULTOR", false, false);
        assertEquals("ROL_INACTIVO", assertThrows(AdministracionException.class, () -> servicio.cambiarRoles(7, JTI, 9,
                new AdminUsuarioRolesRequest(List.of(10L), "Cambio"))).codigo());
        verify(asignaciones, never()).save(any()); verifyNoInteractions(auditoria);
    }
    @Test void delegadoNoPuedeAsignarAdministrador() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 9, false);
        rol(1, "ADMINISTRADOR", true, true);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(AdministracionException.class, () -> servicio.cambiarRoles(7, JTI, 9,
                new AdminUsuarioRolesRequest(List.of(1L), "Cambio"))).status());
        verify(asignaciones, never()).save(any());
    }
    @Test void retirarUltimoAdministradorSeRechaza() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 9, true);
        rol(1, "ADMINISTRADOR", true, true);
        when(asignaciones.findAllById_UsuarioId(9L)).thenReturn(List.of(new UsuarioRol(9L, 1L, FECHA)));
        when(asignaciones.contarAdministradoresActivos()).thenReturn(1L);
        assertEquals("ULTIMO_ADMINISTRADOR", assertThrows(AdministracionException.class, () -> servicio.cambiarRoles(7, JTI, 9,
                new AdminUsuarioRolesRequest(List.of(), "Cambio"))).codigo());
        verify(asignaciones, never()).deleteById(any()); verifyNoInteractions(auditoria);
    }
    @Test void asignaRolPersonalizadoYConservaUsuarioBase() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 9, true, "ADM_ESTADISTICAS");
        rol(2, "USUARIO", true, true); rol(10, "CONSULTOR", true, false);
        vinculo(10, permiso(5, "ADM_ESTADISTICAS"));
        when(asignaciones.findAllById_UsuarioId(9L)).thenReturn(List.of(new UsuarioRol(9L, 2L, FECHA)));
        var resultado = servicio.cambiarRoles(7, JTI, 9, new AdminUsuarioRolesRequest(List.of(2L, 10L), "Cambio"));
        assertEquals(List.of("CONSULTOR", "USUARIO"), resultado.roles().stream().map(AdminUsuarioResponse.RolAsignado::codigo).toList());
        verify(asignaciones).save(argThat(v -> v.getId().equals(new UsuarioRolId(9L, 10L))));
        verify(asignaciones, never()).deleteById(any()); verify(auditoria).save(any(AuditoriaAcceso.class));
    }
    @Test void conjuntoIdenticoNoGeneraAuditoriaNiEscritura() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 9, true);
        rol(2, "USUARIO", true, true);
        when(asignaciones.findAllById_UsuarioId(9L)).thenReturn(List.of(new UsuarioRol(9L, 2L, FECHA)));
        assertEquals(1, servicio.cambiarRoles(7, JTI, 9, new AdminUsuarioRolesRequest(List.of(2L), "Sin cambio")).roles().size());
        verify(asignaciones, never()).save(any()); verify(asignaciones, never()).deleteById(any()); verifyNoInteractions(auditoria);
    }

    @Test void permisosDeRolBaseNoSeModifican() {
        autorizar(PermisoCodigo.ADM_PERMISOS_GESTIONAR, 7, true);
        rol(1, "ADMINISTRADOR", true, true);
        assertEquals("ROL_PROTEGIDO", assertThrows(AdministracionException.class,
                () -> servicio.cambiarPermisos(7, JTI, 1,
                        new AdminRolPermisosRequest(List.of(), "Cambio"))).codigo());
        verifyNoInteractions(permisos, catalogo, auditoria);
    }

    @Test void noReactivaRolPropioInactivo() {
        autorizar(PermisoCodigo.ADM_ROLES_GESTIONAR, 7, true, "ADM_ESTADISTICAS");
        Rol r = rol(10, "CONSULTOR", false, false);
        vinculo(10, permiso(5, "ADM_ESTADISTICAS"));
        when(asignaciones.existsById(new UsuarioRolId(7L, 10L))).thenReturn(true);
        assertEquals("AUTO_MODIFICACION", assertThrows(AdministracionException.class,
                () -> servicio.editar(7, JTI, 10,
                        new AdminRolEditarRequest(null, null, true, "Reactivar"))).codigo());
        assertFalse(r.isActivo());
        verifyNoInteractions(auditoria);
    }

    @Test void noRetiraPermisosQueNoPosee() {
        autorizar(PermisoCodigo.ADM_PERMISOS_GESTIONAR, 7, false);
        rol(10, "CONSULTOR", true, false);
        vinculo(10, permiso(5, "ADM_ESTADISTICAS"));
        assertEquals("DELEGACION_INSUFICIENTE", assertThrows(AdministracionException.class,
                () -> servicio.cambiarPermisos(7, JTI, 10,
                        new AdminRolPermisosRequest(List.of(), "Retirar"))).codigo());
        verify(permisos, never()).deleteById(any());
        verify(permisos, never()).save(any());
        verifyNoInteractions(auditoria);
    }

    @Test void noRetiraRolPersonalizadoConPermisosSuperiores() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 9, false);
        rol(10, "CONSULTOR", true, false);
        vinculo(10, permiso(5, "FIN_DASHBOARD"));
        when(asignaciones.findAllById_UsuarioId(9L)).thenReturn(List.of(new UsuarioRol(9L, 10L, FECHA)));
        assertEquals("DELEGACION_INSUFICIENTE", assertThrows(AdministracionException.class,
                () -> servicio.cambiarRoles(7, JTI, 9,
                        new AdminUsuarioRolesRequest(List.of(), "Retirar"))).codigo());
        verify(asignaciones, never()).deleteById(any());
        verify(asignaciones, never()).save(any());
        verifyNoInteractions(auditoria);
    }

    @Test void otroAdministradorPuedeRetirarRolSiQuedaUnoActivo() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 9, true);
        rol(1, "ADMINISTRADOR", true, true);
        when(asignaciones.findAllById_UsuarioId(9L)).thenReturn(List.of(new UsuarioRol(9L, 1L, FECHA)));
        when(asignaciones.contarAdministradoresActivos()).thenReturn(2L);
        var respuesta = servicio.cambiarRoles(7, JTI, 9, new AdminUsuarioRolesRequest(List.of(), "Retirar"));
        assertTrue(respuesta.roles().isEmpty());
        verify(asignaciones).deleteById(new UsuarioRolId(9L, 1L));
        verify(auditoria).save(any(AuditoriaAcceso.class));
    }

    @Test void administradorBasePuedeAsignarUsuarioSinPermisosFinancierosPropios() {
        autorizar(PermisoCodigo.ADM_ASIGNAR_ROLES, 9, true);
        rol(2, "USUARIO", true, true);
        var respuesta = servicio.cambiarRoles(7, JTI, 9, new AdminUsuarioRolesRequest(List.of(2L), "Asignar"));
        assertEquals("USUARIO", respuesta.roles().getFirst().codigo());
        verify(asignaciones).save(argThat(v -> v.getId().equals(new UsuarioRolId(9L, 2L))));
        verifyNoInteractions(permisos, catalogo);
        verify(auditoria).save(any(AuditoriaAcceso.class));
    }
}
