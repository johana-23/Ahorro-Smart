package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AuthenticatedUserResponse;
import com.smartahorro.smart_ahorro_api.dto.CuentaPerfilRequest;
import com.smartahorro.smart_ahorro_api.dto.CuentaPerfilResponse;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import com.smartahorro.smart_ahorro_api.repository.UsuarioRolRepository;
import com.smartahorro.smart_ahorro_api.repository.RolPermisoRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CuentaService {
    private final UserRepository usuarios;
    private final UsuarioRolRepository roles;
    private final RolPermisoRepository permisos;

    public CuentaService(UserRepository usuarios, UsuarioRolRepository roles, RolPermisoRepository permisos) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.permisos = permisos;
    }

    @Transactional(readOnly = true)
    public AuthenticatedUserResponse identidad(long usuarioId) {
        User usuario = activa(usuarios.findById(usuarioId).orElse(null));
        var rolesActivos = roles.buscarRolesActivos(usuarioId).stream()
                .map(r -> new AuthenticatedUserResponse.RolIdentidad(r.getCodigo(), r.getNombre())).toList();
        return new AuthenticatedUserResponse(usuario.getId(), usuario.getName(), usuario.getEmail(), usuario.isActivo(),
                rolesActivos, List.copyOf(permisos.buscarPermisosEfectivos(usuarioId)));
    }

    @Transactional(readOnly = true)
    public CuentaPerfilResponse consultar(long usuarioId) {
        return respuesta(activa(usuarios.findById(usuarioId).orElse(null)));
    }

    @Transactional
    public CuentaPerfilResponse actualizar(long usuarioId, CuentaPerfilRequest request) {
        User usuario = activa(usuarios.findByIdForUpdate(usuarioId).orElse(null));
        usuario.actualizarNombre(request.nombre());
        return respuesta(usuario);
    }

    private static User activa(User usuario) {
        if (usuario == null || !usuario.isActivo()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Cuenta no disponible");
        }
        return usuario;
    }

    private static CuentaPerfilResponse respuesta(User usuario) {
        return new CuentaPerfilResponse(usuario.getId(), usuario.getName(), usuario.getEmail());
    }
}
