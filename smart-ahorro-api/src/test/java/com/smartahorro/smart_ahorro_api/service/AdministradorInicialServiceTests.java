package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.*;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdministradorInicialServiceTests {
    private final UserRepository usuarios = mock(UserRepository.class);
    private final RolRepository roles = mock(RolRepository.class);
    private final UsuarioRolRepository asignaciones = mock(UsuarioRolRepository.class);
    private final RolPermisoRepository permisos = mock(RolPermisoRepository.class);
    private final PermisoRepository catalogo = mock(PermisoRepository.class);
    private final AuditoriaAccesoRepository auditoria = mock(AuditoriaAccesoRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    private final AdministradorInicialService servicio = new AdministradorInicialService(usuarios, roles,
            asignaciones, permisos, catalogo, auditoria, encoder, factory.getValidator());
    private final char[] clave = "ClaveSintetica123!".toCharArray();
    private static final String NOMBRE = "Administrador Prueba";
    private static final String CORREO = "admin@example.invalid";

    @AfterEach void cerrar() { factory.close(); Arrays.fill(clave, '\0'); }

    private void rolBase(boolean activo, boolean protegido) {
        Rol rol = mock(Rol.class);
        when(rol.getId()).thenReturn(3L);
        when(rol.isActivo()).thenReturn(activo);
        when(rol.isProtegido()).thenReturn(protegido);
        when(roles.findByCodigoForUpdate("ADMINISTRADOR")).thenReturn(Optional.of(rol));
    }

    private void catalogoCompleto() {
        List<RolPermiso> vinculos = new ArrayList<>();
        List<Permiso> lista = new ArrayList<>();
        Set<Long> ids = new HashSet<>();
        long id = 1;
        for (PermisoCodigo codigo : PermisoCodigo.values()) {
            if (!codigo.codigo().startsWith("ADM_")) continue;
            Permiso p = mock(Permiso.class);
            when(p.getCodigo()).thenReturn(codigo.codigo());
            vinculos.add(new RolPermiso(3L, id));
            lista.add(p);
            ids.add(id++);
        }
        when(permisos.findAllById_RolId(3L)).thenReturn(vinculos);
        when(catalogo.findAllById(ids)).thenReturn(lista);
    }

    private void prepararAlta() {
        rolBase(true, true);
        catalogoCompleto();
        when(usuarios.findByEmail(CORREO)).thenReturn(Optional.empty());
        when(encoder.encode(any(CharSequence.class))).thenReturn("hash-simulado");
        User guardado = mock(User.class);
        when(guardado.getId()).thenReturn(25L);
        when(usuarios.saveAndFlush(any(User.class))).thenReturn(guardado);
    }

    @Test void creaCuentaIndependienteConSoloAdminYAuditoriaSinSecretos() {
        prepararAlta();
        assertEquals(25L, servicio.crear("  " + NOMBRE + "  ", "ADMIN@example.invalid", clave));
        var cuenta = ArgumentCaptor.forClass(User.class);
        var asignacion = ArgumentCaptor.forClass(UsuarioRol.class);
        var evento = ArgumentCaptor.forClass(AuditoriaAcceso.class);
        var orden = inOrder(roles, asignaciones, usuarios, auditoria);
        orden.verify(roles).findByCodigoForUpdate("ADMINISTRADOR");
        orden.verify(asignaciones).existsById_RolId(3L);
        orden.verify(usuarios).saveAndFlush(cuenta.capture());
        orden.verify(asignaciones).save(asignacion.capture());
        orden.verify(auditoria).save(evento.capture());
        assertEquals(NOMBRE, cuenta.getValue().getName());
        assertEquals(CORREO, cuenta.getValue().getEmail());
        assertTrue(cuenta.getValue().isActivo());
        assertEquals("hash-simulado", cuenta.getValue().getPassword());
        assertEquals(new UsuarioRolId(25L, 3L), asignacion.getValue().getId());
        verify(asignaciones, times(1)).save(any(UsuarioRol.class));
        assertEquals("ADMINISTRADOR_INICIAL_CREADO", evento.getValue().getAccion());
        assertEquals(Map.of("roles", List.of("ADMINISTRADOR"), "activo", true), evento.getValue().getDespues());
        assertEquals(25L, evento.getValue().getObjetivoId());
        assertNull(evento.getValue().getActorId());
        assertNull(evento.getValue().getAntes());
    }

    @Test void rechazaSegundoBootstrapInclusoSiCuentaPreviaInactiva() {
        rolBase(true, true);
        when(asignaciones.existsById_RolId(3L)).thenReturn(true);
        var error = assertThrows(AdministracionException.class, () -> servicio.crear(NOMBRE, CORREO, clave));
        assertEquals("ADMINISTRADOR_YA_EXISTE", error.codigo());
        verifyNoInteractions(usuarios, encoder, permisos, catalogo, auditoria);
    }

    @Test void rechazaRolBaseAusente() {
        when(roles.findByCodigoForUpdate("ADMINISTRADOR")).thenReturn(Optional.empty());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(AdministracionException.class,
                () -> servicio.crear(NOMBRE, CORREO, clave)).status());
        verifyNoInteractions(usuarios, encoder, asignaciones, auditoria);
    }

    @Test void rechazaRolBaseInactivoONoProtegido() {
        rolBase(false, true);
        assertEquals("RBAC_NO_DISPONIBLE", assertThrows(AdministracionException.class,
                () -> servicio.crear(NOMBRE, CORREO, clave)).codigo());
        rolBase(true, false);
        assertEquals("RBAC_NO_DISPONIBLE", assertThrows(AdministracionException.class,
                () -> servicio.crear(NOMBRE, CORREO, clave)).codigo());
        verifyNoInteractions(usuarios, encoder, asignaciones, auditoria);
    }

    @Test void rechazaCatalogoIncompleto() {
        rolBase(true, true);
        when(permisos.findAllById_RolId(3L)).thenReturn(List.of());
        when(catalogo.findAllById(Set.of())).thenReturn(List.of());
        assertEquals("RBAC_NO_DISPONIBLE", assertThrows(AdministracionException.class,
                () -> servicio.crear(NOMBRE, CORREO, clave)).codigo());
        verifyNoInteractions(usuarios, encoder, auditoria);
    }

    @Test void rechazaCorreoExistenteSinElevarCuenta() {
        rolBase(true, true);
        catalogoCompleto();
        User existente = mock(User.class);
        when(usuarios.findByEmail(CORREO)).thenReturn(Optional.of(existente));
        assertEquals("CORREO_EXISTENTE", assertThrows(AdministracionException.class,
                () -> servicio.crear(NOMBRE, CORREO, clave)).codigo());
        verify(usuarios, never()).saveAndFlush(any());
        verify(asignaciones, never()).save(any());
        verifyNoInteractions(encoder, auditoria);
    }

    @Test void validaDatosYLimiteBcryptAntesDeConsultarBase() {
        for (char[] invalida : List.of("Corta123".toCharArray(), "é".repeat(40).toCharArray(), " ".repeat(12).toCharArray())) {
            assertEquals(HttpStatus.BAD_REQUEST, assertThrows(AdministracionException.class,
                    () -> servicio.crear(NOMBRE, CORREO, invalida)).status());
        }
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(AdministracionException.class,
                () -> servicio.crear(NOMBRE, "correo-invalido", clave)).status());
        verifyNoInteractions(usuarios, roles, asignaciones, encoder, auditoria);
    }

    @Test void noOcultaErrorDeAuditoriaParaPermitirRollbackTransaccional() {
        prepararAlta();
        when(auditoria.save(any(AuditoriaAcceso.class))).thenThrow(new IllegalStateException("fallo simulado"));
        assertThrows(IllegalStateException.class, () -> servicio.crear(NOMBRE, CORREO, clave));
    }
}
