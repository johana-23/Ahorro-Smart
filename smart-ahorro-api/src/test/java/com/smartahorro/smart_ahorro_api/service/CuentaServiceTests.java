package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.CuentaPerfilRequest;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.entity.Rol;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import com.smartahorro.smart_ahorro_api.repository.UsuarioRolRepository;
import com.smartahorro.smart_ahorro_api.repository.RolPermisoRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CuentaServiceTests {
    private final UserRepository usuarios = mock(UserRepository.class);
    private final UsuarioRolRepository roles = mock(UsuarioRolRepository.class);
    private final RolPermisoRepository permisos = mock(RolPermisoRepository.class);
    private final CuentaService cuentas = new CuentaService(usuarios, roles, permisos);

    private User usuario(boolean activo) {
        User usuario = mock(User.class);
        when(usuario.getId()).thenReturn(7L);
        when(usuario.getName()).thenReturn("Cuenta ejemplo");
        when(usuario.getEmail()).thenReturn("cuenta@example.invalid");
        when(usuario.isActivo()).thenReturn(activo);
        return usuario;
    }

    @Test void identidadConservaIdYDevuelvePermisosYRolesVigentes() {
        User usuario = usuario(true);
        when(usuarios.findById(7L)).thenReturn(Optional.of(usuario));
        Rol rol = mock(Rol.class);
        when(rol.getCodigo()).thenReturn("CONSULTOR");
        when(rol.getNombre()).thenReturn("Consultor");
        when(roles.buscarRolesActivos(7L)).thenReturn(List.of(rol));
        when(permisos.buscarPermisosEfectivos(7L)).thenReturn(List.of("ADM_ESTADISTICAS"));
        var identidad = cuentas.identidad(7L);
        assertEquals(7L, identidad.userId());
        assertTrue(identidad.activo());
        assertEquals("CONSULTOR", identidad.roles().getFirst().codigo());
        assertEquals(List.of("ADM_ESTADISTICAS"), identidad.permisos());
    }

    @Test void perfilComunNoRequiereRolFinanciero() {
        User usuario = usuario(true);
        when(usuarios.findById(7L)).thenReturn(Optional.of(usuario));
        assertEquals("cuenta@example.invalid", cuentas.consultar(7L).email());
        verifyNoInteractions(roles, permisos);
    }

    @Test void actualizarNombreNoModificaCorreoNiRoles() {
        User usuario = usuario(true);
        when(usuarios.findByIdForUpdate(7L)).thenReturn(Optional.of(usuario));
        cuentas.actualizar(7L, new CuentaPerfilRequest("  Nombre nuevo  "));
        verify(usuario).actualizarNombre("Nombre nuevo");
        verifyNoInteractions(roles, permisos);
    }

    @Test void cuentaInactivaNoPuedeConsultarIdentidadNiActualizarPerfil() {
        User usuario = usuario(false);
        when(usuarios.findById(7L)).thenReturn(Optional.of(usuario));
        when(usuarios.findByIdForUpdate(7L)).thenReturn(Optional.of(usuario));
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> cuentas.identidad(7L)).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> cuentas.actualizar(7L, new CuentaPerfilRequest("Nombre nuevo"))).getStatusCode());
        verify(usuario, never()).actualizarNombre(anyString());
        verifyNoInteractions(roles, permisos);
    }
}
