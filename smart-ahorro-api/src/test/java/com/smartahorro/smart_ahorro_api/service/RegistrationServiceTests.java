package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.entity.*;
import com.smartahorro.smart_ahorro_api.repository.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RegistrationServiceTests {
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final RolRepository roles = mock(RolRepository.class);
    private final UsuarioRolRepository asignaciones = mock(UsuarioRolRepository.class);
    private final AuditoriaAccesoRepository auditoria = mock(AuditoriaAccesoRepository.class);
    private final RegistrationService service = new RegistrationService(users, encoder, roles, asignaciones, auditoria);
    private final RegisterRequest request = new RegisterRequest("Usuario Prueba", "PRUEBA@example.invalid", "ClavePrueba123");

    @Test void registroAsignaExclusivamenteUsuarioYAuditaSinSecretos() {
        Rol rol = mock(Rol.class);
        when(rol.isActivo()).thenReturn(true);
        when(rol.isProtegido()).thenReturn(true);
        when(rol.getId()).thenReturn(7L);
        when(roles.findByCodigo("USUARIO")).thenReturn(Optional.of(rol));
        when(users.findByEmail("prueba@example.invalid")).thenReturn(Optional.empty());
        when(encoder.encode(request.password())).thenReturn("hash");
        User guardado = mock(User.class);
        when(guardado.getId()).thenReturn(11L);
        when(users.saveAndFlush(any(User.class))).thenReturn(guardado);
        assertEquals(11L, service.register(request));
        var asignacion = ArgumentCaptor.forClass(UsuarioRol.class);
        verify(asignaciones).save(asignacion.capture());
        assertEquals(new UsuarioRolId(11L, 7L), asignacion.getValue().getId());
        var evento = ArgumentCaptor.forClass(AuditoriaAcceso.class);
        verify(auditoria).save(evento.capture());
        assertEquals("ROL_INICIAL_ASIGNADO", evento.getValue().getAccion());
        assertEquals(11L, evento.getValue().getObjetivoId());
        assertEquals(Map.of("roles", List.of("USUARIO")), evento.getValue().getDespues());
        assertNull(evento.getValue().getActorId());
        verify(roles).findByCodigo("USUARIO");
        verifyNoMoreInteractions(roles);
    }

    @Test void sinRolBaseNoSeCreaCuenta() {
        when(users.findByEmail("prueba@example.invalid")).thenReturn(Optional.empty());
        when(roles.findByCodigo("USUARIO")).thenReturn(Optional.empty());
        var error = assertThrows(ResponseStatusException.class, () -> service.register(request));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        verify(users, never()).saveAndFlush(any());
        verifyNoInteractions(asignaciones, auditoria, encoder);
    }
}
