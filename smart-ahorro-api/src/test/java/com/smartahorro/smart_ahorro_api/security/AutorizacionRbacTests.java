package com.smartahorro.smart_ahorro_api.security;

import com.smartahorro.smart_ahorro_api.repository.RolPermisoRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AutorizacionRbacTests {
    private final RolPermisoRepository permisos = mock(RolPermisoRepository.class);
    private final AutorizacionRbac rbac = new AutorizacionRbac(permisos);

    private JwtAuthenticationToken token(String sujeto) {
        Instant ahora = Instant.now();
        Jwt jwt = Jwt.withTokenValue("jwt-simulado").header("alg", "RS256")
                .subject(sujeto).issuedAt(ahora).expiresAt(ahora.plusSeconds(900))
                .claim("roles", List.of("ADMINISTRADOR")).build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ADM_ESTADISTICAS")));
    }

    @Test void permisoFinancieroNoConcedeAdministracion() {
        when(permisos.buscarPermisosEfectivos(7L)).thenReturn(List.of("FIN_DASHBOARD"));
        assertTrue(rbac.permite(token("7"), PermisoCodigo.FIN_DASHBOARD));
        assertFalse(rbac.permite(token("7"), PermisoCodigo.ADM_ESTADISTICAS));
        verify(permisos, times(2)).buscarPermisosEfectivos(7L);
    }

    @Test void cambiosDePermisosSeAplicanConElMismoToken() {
        var jwt = token("7");
        when(permisos.buscarPermisosEfectivos(7L)).thenReturn(List.of("ADM_ESTADISTICAS"), List.of());
        assertTrue(rbac.permite(jwt, PermisoCodigo.ADM_ESTADISTICAS));
        assertFalse(rbac.permite(jwt, PermisoCodigo.ADM_ESTADISTICAS));
    }

    @Test void administradorSinPermisoFinancieroNoAccedeADashboard() {
        when(permisos.buscarPermisosEfectivos(7L)).thenReturn(List.of("ADM_ESTADISTICAS"));
        assertFalse(rbac.permite(token("7"), PermisoCodigo.FIN_DASHBOARD));
    }

    @Test void sinPermisosNoSeConcedeAcceso() {
        when(permisos.buscarPermisosEfectivos(7L)).thenReturn(List.of());
        assertFalse(rbac.permite(token("7"), PermisoCodigo.FIN_METAS));
    }

    @Test void anonimoYIdentificadorInvalidoNoConsultanPersistencia() {
        var anonimo = new AnonymousAuthenticationToken("test", "anonymous",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
        assertFalse(rbac.permite(anonimo, PermisoCodigo.FIN_METAS));
        assertFalse(rbac.permite(token("-1"), PermisoCodigo.FIN_METAS));
        assertFalse(rbac.permite(token("no-numerico"), PermisoCodigo.FIN_METAS));
        verifyNoInteractions(permisos);
    }

    @Test void errorDeConsultaNuncaConcedePermisos() {
        when(permisos.buscarPermisosEfectivos(7L)).thenThrow(new DataAccessResourceFailureException("Fallo simulado"));
        assertThrows(AutorizacionNoDisponibleException.class,
                () -> rbac.permite(token("7"), PermisoCodigo.FIN_METAS));
    }
}
