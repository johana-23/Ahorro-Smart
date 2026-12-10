package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.Rol;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SeguridadAdministrativaTests {
    private final RolRepository roles = mock(RolRepository.class);
    private final UserRepository usuarios = mock(UserRepository.class);
    private final RolPermisoRepository permisos = mock(RolPermisoRepository.class);
    private final UsuarioRolRepository asignaciones = mock(UsuarioRolRepository.class);
    private final TokenRevocationService sesiones = mock(TokenRevocationService.class);
    private final SeguridadAdministrativa seguridad = new SeguridadAdministrativa(roles, usuarios, permisos, asignaciones, sesiones);
    private final User actor = new User("Actor", "actor@example.invalid", "hash");
    private final User objetivo = new User("Objetivo", "objetivo@example.invalid", "hash");

    private void preparar() {
        Rol rol = mock(Rol.class);
        when(rol.isActivo()).thenReturn(true);
        when(rol.isProtegido()).thenReturn(true);
        when(roles.findByCodigoForUpdate("ADMINISTRADOR")).thenReturn(Optional.of(rol));
        when(usuarios.findByIdForUpdate(9L)).thenReturn(Optional.of(actor));
        when(usuarios.findByIdForUpdate(7L)).thenReturn(Optional.of(objetivo));
        when(sesiones.isActive("jti", 9L)).thenReturn(true);
        when(permisos.buscarPermisosEfectivos(9L)).thenReturn(List.of("ADM_USUARIOS_ESTADO"));
        when(asignaciones.buscarCodigosRolesActivos(9L)).thenReturn(List.of("ADMINISTRADOR"));
    }

    @Test void bloqueaRolLuegoUsuariosEnOrdenYRevalidaSesionPermiso() {
        preparar();
        var contexto = seguridad.bloquearYAutorizar(9, "jti", 7, PermisoCodigo.ADM_USUARIOS_ESTADO);
        assertSame(actor, contexto.actor());
        assertSame(objetivo, contexto.objetivo());
        assertTrue(contexto.administrador());
        var orden = inOrder(roles, usuarios, sesiones, permisos, asignaciones);
        orden.verify(roles).findByCodigoForUpdate("ADMINISTRADOR");
        orden.verify(usuarios).findByIdForUpdate(7L);
        orden.verify(usuarios).findByIdForUpdate(9L);
        orden.verify(sesiones).isActive("jti", 9L);
        orden.verify(permisos).buscarPermisosEfectivos(9L);
        orden.verify(asignaciones).buscarCodigosRolesActivos(9L);
    }

    @Test void permisoRevocadoAntesDelBloqueoDeniega() {
        preparar();
        when(permisos.buscarPermisosEfectivos(9L)).thenReturn(List.of());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(AdministracionException.class,
                () -> seguridad.bloquearYAutorizar(9, "jti", 7, PermisoCodigo.ADM_USUARIOS_ESTADO)).status());
    }

    @Test void sesionRevocadaAntesDelBloqueoDeniega() {
        preparar();
        when(sesiones.isActive("jti", 9L)).thenReturn(false);
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(AdministracionException.class,
                () -> seguridad.bloquearYAutorizar(9, "jti", 7, PermisoCodigo.ADM_USUARIOS_ESTADO)).status());
        verifyNoInteractions(permisos, asignaciones);
    }

    @Test void rolAnclaAusenteFallaCerrado() {
        when(roles.findByCodigoForUpdate("ADMINISTRADOR")).thenReturn(Optional.empty());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(AdministracionException.class,
                () -> seguridad.bloquearYAutorizar(9, "jti", 7, PermisoCodigo.ADM_USUARIOS_ESTADO)).status());
        verifyNoInteractions(usuarios, sesiones, permisos, asignaciones);
    }

    @Test void cuentaInactivaNoAutorizaAunqueSesionParezcaValida() {
        preparar();
        actor.actualizarEstado(false);
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(AdministracionException.class,
                () -> seguridad.bloquearYAutorizar(9, "jti", 7, PermisoCodigo.ADM_USUARIOS_ESTADO)).status());
        verifyNoInteractions(sesiones, permisos, asignaciones);
    }

    @Test void objetivoInexistenteNoEntregaContexto() {
        preparar();
        when(usuarios.findByIdForUpdate(7L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(AdministracionException.class,
                () -> seguridad.bloquearYAutorizar(9, "jti", 7, PermisoCodigo.ADM_USUARIOS_ESTADO)).status());
        verifyNoInteractions(asignaciones);
    }

    @Test void falloDePersistenciaEnRevalidacionDeniega() {
        preparar();
        when(permisos.buscarPermisosEfectivos(9L)).thenThrow(
                new org.springframework.dao.DataAccessResourceFailureException("Fallo simulado"));
        var error = assertThrows(AdministracionException.class,
                () -> seguridad.bloquearYAutorizar(9, "jti", 7, PermisoCodigo.ADM_USUARIOS_ESTADO));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.status());
        assertEquals("RBAC_NO_DISPONIBLE", error.codigo());
        verifyNoInteractions(asignaciones);
    }

    @Test void actorYObjetivoIgualesBloqueanUsuarioUnaSolaVez() {
        preparar();
        var contexto = seguridad.bloquearYAutorizar(9, "jti", 9, PermisoCodigo.ADM_USUARIOS_ESTADO);
        assertSame(actor, contexto.actor());
        assertSame(actor, contexto.objetivo());
        verify(usuarios, times(1)).findByIdForUpdate(9L);
        verify(usuarios, never()).findByIdForUpdate(7L);
    }
}
