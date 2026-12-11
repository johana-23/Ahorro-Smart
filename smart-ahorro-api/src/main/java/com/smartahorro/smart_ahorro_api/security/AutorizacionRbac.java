package com.smartahorro.smart_ahorro_api.security;

import com.smartahorro.smart_ahorro_api.repository.RolPermisoRepository;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;

@Component
public class AutorizacionRbac {
    private final RolPermisoRepository permisos;

    public AutorizacionRbac(RolPermisoRepository permisos) {
        this.permisos = permisos;
    }

    public boolean permite(Authentication autenticacion, PermisoCodigo permiso) {
        if (!(autenticacion instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) return false;
        long usuarioId;
        try {
            usuarioId = Long.parseLong(jwt.getToken().getSubject());
            if (usuarioId <= 0) return false;
        } catch (NumberFormatException ex) {
            return false;
        }
        try {
            // Sin cache ni autoridades derivadas de claims: cada peticion consulta MySQL.
            return permisos.buscarPermisosEfectivos(usuarioId).contains(permiso.codigo());
        } catch (DataAccessException | TransactionException ex) {
            throw new AutorizacionNoDisponibleException();
        }
    }
}
