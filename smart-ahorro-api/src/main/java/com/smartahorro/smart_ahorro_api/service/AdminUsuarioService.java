package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import com.smartahorro.smart_ahorro_api.security.RolBase;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUsuarioService {
    private final UserRepository usuarios;
    private final UsuarioRolRepository roles;
    private final RolPermisoRepository permisos;
    private final SeguridadAdministrativa seguridad;
    private final TokenRevocationService sesiones;
    private final AuditoriaAccesoRepository auditoria;

    public AdminUsuarioService(UserRepository usuarios, UsuarioRolRepository roles,
            RolPermisoRepository permisos, SeguridadAdministrativa seguridad,
            TokenRevocationService sesiones, AuditoriaAccesoRepository auditoria) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.permisos = permisos;
        this.seguridad = seguridad;
        this.sesiones = sesiones;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public PaginaAdministrativa<AdminUsuarioResponse> listar(String busqueda, Boolean activo, String rol,
            int pagina, int tamano) {
        String texto = busqueda == null ? "" : busqueda.strip();
        String codigo = rol == null ? "" : rol.strip().toUpperCase(Locale.ROOT);
        if (pagina < 1 || tamano < 1 || tamano > 100 || (long)(pagina - 1) * tamano > Integer.MAX_VALUE
                || texto.length() > 255 || codigo.length() > 50
                || (!codigo.isEmpty() && !codigo.matches("[A-Z][A-Z0-9_]*"))) {
            throw error(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Filtros o paginacion invalidos");
        }
        var resultado = usuarios.buscarAdministracion(texto, activo, codigo,
                PageRequest.of(pagina - 1, tamano, Sort.by("id")));
        List<Long> ids = resultado.getContent().stream().map(User::getId).toList();
        var porUsuario = ids.isEmpty() ? Map.<Long, List<UsuarioRolRepository.RolAsignado>>of()
                : roles.buscarRolesAsignados(ids).stream().collect(Collectors.groupingBy(UsuarioRolRepository.RolAsignado::getUsuarioId));
        return new PaginaAdministrativa<>(resultado.getContent().stream()
                .map(u -> respuesta(u, porUsuario.getOrDefault(u.getId(), List.of()))).toList(),
                pagina, tamano, resultado.getTotalElements());
    }

    @Transactional(readOnly = true)
    public AdminUsuarioResponse consultar(long id) {
        validarId(id);
        User usuario = usuarios.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "NOT_FOUND", "La cuenta no existe"));
        return respuesta(usuario, roles.buscarRolesAsignados(List.of(id)));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminUsuarioResponse cambiarEstado(long actorId, String jti, long id, AdminUsuarioEstadoRequest request) {
        validarId(id);
        if (request == null || request.activo() == null || request.motivo() == null
                || request.motivo().isBlank() || request.motivo().length() > 255) {
            throw error(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Estado y motivo obligatorios");
        }
        var contexto = seguridad.bloquearYAutorizar(actorId, jti, id, PermisoCodigo.ADM_USUARIOS_ESTADO);
        User objetivo = contexto.objetivo();
        if (actorId == id) {
            throw error(HttpStatus.FORBIDDEN, "AUTO_MODIFICACION", "No puede cambiar el estado de su propia cuenta");
        }
        List<UsuarioRolRepository.RolAsignado> asignados = roles.buscarRolesAsignados(List.of(id));
        boolean adminObjetivo = asignados.stream().anyMatch(r -> RolBase.ADMINISTRADOR.codigo().equals(r.getCodigo()));
        // Un rol delegado no puede administrar la cuenta de un administrador base ni de un superior administrativo.
        if (!contexto.administrador() && (adminObjetivo || permisos.buscarPermisosAsignadosActivos(id).stream()
                .filter(c -> c.startsWith("ADM_")).anyMatch(c -> !contexto.permisos().contains(c)))) {
            throw error(HttpStatus.FORBIDDEN, "DELEGACION_INSUFICIENTE", "No puede gestionar esta cuenta administrativa");
        }
        boolean anterior = objetivo.isActivo();
        if (anterior == request.activo()) return respuesta(objetivo, asignados);
        if (anterior && adminObjetivo && roles.contarAdministradoresActivos() <= 1) {
            throw error(HttpStatus.CONFLICT, "ULTIMO_ADMINISTRADOR", "Debe conservar al menos un administrador activo");
        }
        objetivo.actualizarEstado(request.activo());
        // Ambos cambios se confirman juntos; reactivar nunca restaura sesiones anteriores.
        sesiones.revokeUser(id);
        auditoria.save(new AuditoriaAcceso(actorId, "ESTADO_USUARIO_CAMBIADO", "USUARIO", id,
                Map.of("activo", anterior), Map.of("activo", request.activo()), request.motivo(),
                LocalDateTime.now(ZoneOffset.UTC), "ADMINISTRACION", "EXITOSO"));
        return respuesta(objetivo, asignados);
    }

    private static AdminUsuarioResponse respuesta(User usuario, List<UsuarioRolRepository.RolAsignado> asignados) {
        return new AdminUsuarioResponse(usuario.getId(), usuario.getName(), usuario.getEmail(), usuario.isActivo(),
                usuario.getCreatedAt(), asignados.stream().map(r -> new AdminUsuarioResponse.RolAsignado(
                        r.getRolId(), r.getCodigo(), r.getNombre(), Boolean.TRUE.equals(r.getActivo()))).toList());
    }

    private static void validarId(long id) {
        if (id <= 0) throw error(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Identificador invalido");
    }

    private static AdministracionException error(HttpStatus status, String codigo, String mensaje) {
        return new AdministracionException(status, codigo, mensaje);
    }
}
