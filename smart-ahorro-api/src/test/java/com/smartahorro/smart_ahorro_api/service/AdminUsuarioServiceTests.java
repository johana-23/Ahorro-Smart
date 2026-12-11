package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AdminUsuarioEstadoRequest;
import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminUsuarioServiceTests {
    private final UserRepository usuarios = mock(UserRepository.class);
    private final UsuarioRolRepository roles = mock(UsuarioRolRepository.class);
    private final RolPermisoRepository permisos = mock(RolPermisoRepository.class);
    private final SeguridadAdministrativa seguridad = mock(SeguridadAdministrativa.class);
    private final TokenRevocationService sesiones = mock(TokenRevocationService.class);
    private final AuditoriaAccesoRepository auditoria = mock(AuditoriaAccesoRepository.class);
    private final AdminUsuarioService servicio = new AdminUsuarioService(usuarios, roles, permisos, seguridad, sesiones, auditoria);
    private static final String JTI = "sesion-simulada";

    private User usuario(long id, boolean activo) {
        User u = new User("Usuario ejemplo", "ejemplo@example.invalid", "hash-simulado");
        ReflectionTestUtils.setField(u, "id", id);
        u.actualizarEstado(activo);
        return u;
    }

    private UsuarioRolRepository.RolAsignado rol(String codigo) {
        var r = mock(UsuarioRolRepository.RolAsignado.class);
        when(r.getUsuarioId()).thenReturn(9L);
        when(r.getRolId()).thenReturn(2L);
        when(r.getCodigo()).thenReturn(codigo);
        when(r.getNombre()).thenReturn(codigo);
        when(r.getActivo()).thenReturn(true);
        return r;
    }

    private User preparar(boolean activo, boolean admin, String codigo) {
        User objetivo = usuario(9, activo);
        when(seguridad.bloquearYAutorizar(7L, JTI, 9L, PermisoCodigo.ADM_USUARIOS_ESTADO))
                .thenReturn(new SeguridadAdministrativa.Contexto(usuario(7, true), objetivo,
                        Set.of("ADM_USUARIOS_ESTADO"), admin));
        var asignado = rol(codigo);
        when(roles.buscarRolesAsignados(List.of(9L))).thenReturn(List.of(asignado));
        return objetivo;
    }

    @Test void listadoPaginadoIncluyeRolesDeCuentaInactiva() {
        User objetivo = usuario(9, false);
        when(usuarios.buscarAdministracion(eq("ejemplo"), eq(false), eq("USUARIO"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(objetivo)));
        var asignado = rol("USUARIO");
        when(roles.buscarRolesAsignados(List.of(9L))).thenReturn(List.of(asignado));
        var pagina = servicio.listar(" ejemplo ", false, "usuario", 1, 20);
        assertEquals(1L, pagina.total());
        assertFalse(pagina.items().getFirst().activo());
        assertEquals("USUARIO", pagina.items().getFirst().roles().getFirst().codigo());
        var captor = ArgumentCaptor.forClass(Pageable.class);
        verify(usuarios).buscarAdministracion(eq("ejemplo"), eq(false), eq("USUARIO"), captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(20, captor.getValue().getPageSize());
    }

    @Test void detalleInexistenteRetorna404() {
        when(usuarios.findById(9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(AdministracionException.class,
                () -> servicio.consultar(9)).status());
    }

    @Test void paginacionInvalidaNoConsultaDatos() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(AdministracionException.class,
                () -> servicio.listar("", null, "", 1, 101)).status());
        verifyNoInteractions(usuarios, roles);
    }

    @Test void desactivarRevocaSesionesYRegistraAuditoria() {
        User objetivo = preparar(true, true, "USUARIO");
        var resultado = servicio.cambiarEstado(7, JTI, 9, new AdminUsuarioEstadoRequest(false, " Revision "));
        assertFalse(resultado.activo());
        assertFalse(objetivo.isActivo());
        verify(sesiones).revokeUser(9L);
        var evento = ArgumentCaptor.forClass(AuditoriaAcceso.class);
        verify(auditoria).save(evento.capture());
        assertEquals(Map.of("activo", true), evento.getValue().getAntes());
        assertEquals(Map.of("activo", false), evento.getValue().getDespues());
        assertEquals("Revision", evento.getValue().getMotivo());
        assertEquals(Long.valueOf(7), evento.getValue().getActorId());
    }

    @Test void reactivarNoRestauraSesionesPrevias() {
        preparar(false, true, "USUARIO");
        assertTrue(servicio.cambiarEstado(7, JTI, 9, new AdminUsuarioEstadoRequest(true, "Revision")).activo());
        verify(sesiones).revokeUser(9L);
        verify(auditoria).save(any(AuditoriaAcceso.class));
    }

    @Test void mismoEstadoEsIdempotente() {
        preparar(true, true, "USUARIO");
        assertTrue(servicio.cambiarEstado(7, JTI, 9, new AdminUsuarioEstadoRequest(true, "Revision")).activo());
        verifyNoInteractions(sesiones, auditoria);
    }

    @Test void noPermiteCambiarEstadoPropio() {
        User actor = usuario(7, true);
        when(seguridad.bloquearYAutorizar(7L, JTI, 7L, PermisoCodigo.ADM_USUARIOS_ESTADO))
                .thenReturn(new SeguridadAdministrativa.Contexto(actor, actor, Set.of("ADM_USUARIOS_ESTADO"), true));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(AdministracionException.class,
                () -> servicio.cambiarEstado(7, JTI, 7, new AdminUsuarioEstadoRequest(false, "Revision"))).status());
        verifyNoInteractions(sesiones, auditoria);
    }

    @Test void protegeUltimoAdministrador() {
        User objetivo = preparar(true, true, "ADMINISTRADOR");
        when(roles.contarAdministradoresActivos()).thenReturn(1L);
        assertEquals("ULTIMO_ADMINISTRADOR", assertThrows(AdministracionException.class,
                () -> servicio.cambiarEstado(7, JTI, 9, new AdminUsuarioEstadoRequest(false, "Revision"))).codigo());
        assertTrue(objetivo.isActivo());
        verifyNoInteractions(sesiones, auditoria);
    }

    @Test void permiteDesactivarOtroAdministradorCuandoQuedaUno() {
        preparar(true, true, "ADMINISTRADOR");
        when(roles.contarAdministradoresActivos()).thenReturn(2L);
        assertFalse(servicio.cambiarEstado(7, JTI, 9, new AdminUsuarioEstadoRequest(false, "Revision")).activo());
        verify(sesiones).revokeUser(9L);
    }

    @Test void delegadoNoPuedeReactivarCuentaAdministradora() {
        preparar(false, false, "ADMINISTRADOR");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(AdministracionException.class,
                () -> servicio.cambiarEstado(7, JTI, 9, new AdminUsuarioEstadoRequest(true, "Revision"))).status());
        verifyNoInteractions(sesiones, auditoria);
    }

    @Test void delegadoNoGestionaSuperiorAdministrativoPersonalizado() {
        preparar(false, false, "PERSONALIZADO");
        when(permisos.buscarPermisosAsignadosActivos(9L)).thenReturn(List.of("ADM_ASIGNAR_ROLES"));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(AdministracionException.class,
                () -> servicio.cambiarEstado(7, JTI, 9, new AdminUsuarioEstadoRequest(true, "Revision"))).status());
        verifyNoInteractions(sesiones, auditoria);
    }

    @Test void motivoVacioRechazadoAntesDeBloquear() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(AdministracionException.class,
                () -> servicio.cambiarEstado(7, JTI, 9, new AdminUsuarioEstadoRequest(false, "  "))).status());
        verifyNoInteractions(seguridad, sesiones, auditoria);
    }
}
