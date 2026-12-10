package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.RolRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import com.smartahorro.smart_ahorro_api.repository.RolPermisoRepository;
import com.smartahorro.smart_ahorro_api.repository.UsuarioRolRepository;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import com.smartahorro.smart_ahorro_api.security.RolBase;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.TransactionException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Todas las futuras mutaciones RBAC deben adquirir el mismo bloqueo primero. */
@Service
public class SeguridadAdministrativa {
    private final RolRepository roles;
    private final UserRepository usuarios;
    private final RolPermisoRepository permisos;
    private final UsuarioRolRepository asignaciones;
    private final TokenRevocationService sesiones;

    public SeguridadAdministrativa(RolRepository roles, UserRepository usuarios,
            RolPermisoRepository permisos, UsuarioRolRepository asignaciones, TokenRevocationService sesiones) {
        this.roles = roles;
        this.usuarios = usuarios;
        this.permisos = permisos;
        this.asignaciones = asignaciones;
        this.sesiones = sesiones;
    }

    public record Contexto(User actor, User objetivo, Set<String> permisos, boolean administrador) {}

    /** Requiere transaccion externa READ_COMMITTED. Orden: rol base, usuarios por ID, tokens. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Contexto bloquearYAutorizar(long actorId, String jti, long objetivoId, PermisoCodigo permiso) {
        try {
            return verificar(actorId, jti, objetivoId, permiso);
        } catch (DataAccessException | TransactionException ex) {
            throw new AdministracionException(HttpStatus.SERVICE_UNAVAILABLE, "RBAC_NO_DISPONIBLE",
                    "No se pudo verificar la administracion");
        }
    }

    private Contexto verificar(long actorId, String jti, long objetivoId, PermisoCodigo permiso) {
        roles.findByCodigoForUpdate(RolBase.ADMINISTRADOR.codigo())
                .filter(r -> r.isActivo() && r.isProtegido())
                .orElseThrow(() -> new AdministracionException(HttpStatus.SERVICE_UNAVAILABLE,
                        "RBAC_NO_DISPONIBLE", "No se pudo verificar la administracion"));
        User menor = usuarios.findByIdForUpdate(Math.min(actorId, objetivoId)).orElse(null);
        User mayor = actorId == objetivoId ? menor : usuarios.findByIdForUpdate(Math.max(actorId, objetivoId)).orElse(null);
        User actor = actorId <= objetivoId ? menor : mayor;
        User objetivo = actorId <= objetivoId ? mayor : menor;
        if (actor == null || !actor.isActivo() || !sesiones.isActive(jti, actorId)) {
            throw new AdministracionException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Sesion no disponible");
        }
        Set<String> efectivos = Set.copyOf(permisos.buscarPermisosEfectivos(actorId));
        if (!efectivos.contains(permiso.codigo())) {
            throw new AdministracionException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Permiso insuficiente");
        }
        if (objetivo == null) {
            throw new AdministracionException(HttpStatus.NOT_FOUND, "NOT_FOUND", "La cuenta no existe");
        }
        boolean administrador = asignaciones.buscarCodigosRolesActivos(actorId).contains(RolBase.ADMINISTRADOR.codigo());
        return new Contexto(actor, objetivo, efectivos, administrador);
    }
}
