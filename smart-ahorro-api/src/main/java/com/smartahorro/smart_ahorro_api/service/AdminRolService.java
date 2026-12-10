package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.entity.*;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import com.smartahorro.smart_ahorro_api.security.RolBase;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminRolService {
    private final RolRepository roles;
    private final PermisoRepository catalogo;
    private final RolPermisoRepository permisos;
    private final UsuarioRolRepository asignaciones;
    private final SeguridadAdministrativa seguridad;
    private final AuditoriaAccesoRepository auditoria;

    public AdminRolService(RolRepository roles, PermisoRepository catalogo, RolPermisoRepository permisos,
            UsuarioRolRepository asignaciones, SeguridadAdministrativa seguridad, AuditoriaAccesoRepository auditoria) {
        this.roles = roles;
        this.catalogo = catalogo;
        this.permisos = permisos;
        this.asignaciones = asignaciones;
        this.seguridad = seguridad;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public List<AdminPermisoResponse> catalogo() {
        return catalogo.findAllByOrderByModuloAscCodigoAsc().stream().map(AdminRolService::dto).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminRolResponse> listar() {
        return roles.findAllByOrderByCodigoAsc().stream().map(r -> respuesta(r, permisosDe(r))).toList();
    }

    @Transactional(readOnly = true)
    public AdminRolResponse consultar(long id) {
        Rol r = buscar(id);
        return respuesta(r, permisosDe(r));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminRolResponse crear(long actor, String jti, AdminRolCrearRequest req) {
        if (req == null || req.codigo() == null || !req.codigo().matches("[A-Z][A-Z0-9_]{0,49}")) throw invalido();
        String nombre = obligatorio(req.nombre(), 100);
        String descripcion = descripcion(req.descripcion());
        String motivo = obligatorio(req.motivo(), 255);
        seguridad.bloquearYAutorizar(actor, jti, actor, PermisoCodigo.ADM_ROLES_GESTIONAR);
        if (RolBase.ADMINISTRADOR.codigo().equals(req.codigo()) || RolBase.USUARIO.codigo().equals(req.codigo())
                || roles.findByCodigo(req.codigo()).isPresent()) {
            throw error(HttpStatus.CONFLICT, "ROL_DUPLICADO", "El codigo de rol ya existe");
        }
        Rol r = roles.save(new Rol(req.codigo(), nombre, descripcion, ahora()));
        registrar(actor, "ROL_CREADO", "ROL", r.getId(), null, estado(r), motivo);
        return respuesta(r, List.of());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminRolResponse editar(long actor, String jti, long id, AdminRolEditarRequest req) {
        if (req == null || (req.nombre() == null && req.descripcion() == null && req.activo() == null)) throw invalido();
        String motivo = obligatorio(req.motivo(), 255);
        var ctx = seguridad.bloquearYAutorizar(actor, jti, actor, PermisoCodigo.ADM_ROLES_GESTIONAR);
        Rol r = buscar(id);
        exigirPersonalizado(r);
        List<Permiso> anteriores = permisosDe(r);
        exigirDelegacion(ctx, anteriores);
        String nombre = req.nombre() == null ? r.getNombre() : obligatorio(req.nombre(), 100);
        String desc = req.descripcion() == null ? r.getDescripcion() : descripcion(req.descripcion());
        boolean activo = req.activo() == null ? r.isActivo() : req.activo();
        if (nombre.equals(r.getNombre()) && Objects.equals(desc, r.getDescripcion()) && activo == r.isActivo())
            return respuesta(r, anteriores);
        // Cambiar el estado de un rol propio puede ampliar o retirar privilegios propios.
        if (activo != r.isActivo()) exigirNoPropio(actor, r);
        Map<String, Object> antes = estado(r);
        r.actualizar(nombre, desc, activo, ahora());
        registrar(actor, "ROL_MODIFICADO", "ROL", id, antes, estado(r), motivo);
        return respuesta(r, anteriores);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminRolResponse cambiarPermisos(long actor, String jti, long id, AdminRolPermisosRequest req) {
        if (req == null) throw invalido();
        Set<Long> deseados = ids(req.permisoIds());
        if (deseados.size() > PermisoCodigo.values().length) throw invalido();
        String motivo = obligatorio(req.motivo(), 255);
        var ctx = seguridad.bloquearYAutorizar(actor, jti, actor, PermisoCodigo.ADM_PERMISOS_GESTIONAR);
        Rol r = buscar(id);
        exigirPersonalizado(r);
        List<Permiso> anteriores = permisosDe(r);
        List<Permiso> nuevos = resolverPermisos(deseados);
        exigirDelegacion(ctx, anteriores);
        exigirDelegacion(ctx, nuevos);
        Set<Long> actuales = anteriores.stream().map(Permiso::getId).collect(Collectors.toSet());
        if (actuales.equals(deseados)) return respuesta(r, anteriores);
        exigirNoPropio(actor, r);
        for (Long p : actuales) if (!deseados.contains(p)) permisos.deleteById(new RolPermisoId(id, p));
        for (Long p : deseados) if (!actuales.contains(p)) permisos.save(new RolPermiso(id, p));
        registrar(actor, "PERMISOS_ROL_CAMBIADOS", "ROL", id,
                Map.of("permisoIds", ordenados(actuales)), Map.of("permisoIds", ordenados(deseados)), motivo);
        return respuesta(r, nuevos);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminUsuarioResponse cambiarRoles(long actor, String jti, long id, AdminUsuarioRolesRequest req) {
        if (id <= 0 || req == null) throw invalido();
        Set<Long> deseados = ids(req.rolIds());
        String motivo = obligatorio(req.motivo(), 255);
        var ctx = seguridad.bloquearYAutorizar(actor, jti, id, PermisoCodigo.ADM_ASIGNAR_ROLES);
        if (actor == id) throw prohibido("AUTO_MODIFICACION", "No puede modificar sus propios roles");
        Set<Long> actuales = asignaciones.findAllById_UsuarioId(id).stream()
                .map(v -> v.getId().getRolId()).collect(Collectors.toSet());
        // Resolver todo antes de escribir. Conservar asignaciones inactivas existentes es valido;
        // no crear una nueva asignacion a un rol inactivo.
        Map<Long, Rol> encontrados = new TreeMap<>();
        Set<Long> union = new TreeSet<>(actuales);
        union.addAll(deseados);
        for (Long rolId : union) encontrados.put(rolId, buscar(rolId));
        if (!ctx.administrador() && (actuales.stream().map(encontrados::get).anyMatch(AdminRolService::esAdmin)
                || permisos.buscarPermisosAsignadosActivos(id).stream().filter(c -> c.startsWith("ADM_"))
                        .anyMatch(c -> !ctx.permisos().contains(c)))) {
            throw prohibido("DELEGACION_INSUFICIENTE", "No puede gestionar esta cuenta administrativa");
        }
        for (Long rolId : union) {
            boolean anterior = actuales.contains(rolId), nuevo = deseados.contains(rolId);
            if (anterior == nuevo) continue;
            Rol r = encontrados.get(rolId);
            if (nuevo && !r.isActivo()) throw error(HttpStatus.CONFLICT, "ROL_INACTIVO", "No puede asignar un rol inactivo");
            if (esAdmin(r)) {
                if (!ctx.administrador()) throw prohibido("DELEGACION_INSUFICIENTE", "Solo otro administrador puede cambiar este rol");
                if (!nuevo && ctx.objetivo().isActivo() && asignaciones.contarAdministradoresActivos() <= 1)
                    throw error(HttpStatus.CONFLICT, "ULTIMO_ADMINISTRADOR", "Debe conservar al menos un administrador activo");
            } else if (!(r.isProtegido() && RolBase.USUARIO.codigo().equals(r.getCodigo()) && ctx.administrador())) {
                exigirDelegacion(ctx, permisosDe(r));
            }
        }
        if (!actuales.equals(deseados)) {
            for (Long rolId : actuales) if (!deseados.contains(rolId)) asignaciones.deleteById(new UsuarioRolId(id, rolId));
            for (Long rolId : deseados) if (!actuales.contains(rolId)) asignaciones.save(new UsuarioRol(id, rolId, ahora()));
            registrar(actor, "ROLES_USUARIO_CAMBIADOS", "USUARIO", id,
                    Map.of("rolIds", ordenados(actuales)), Map.of("rolIds", ordenados(deseados)), motivo);
        }
        User u = ctx.objetivo();
        return new AdminUsuarioResponse(u.getId(), u.getName(), u.getEmail(), u.isActivo(), u.getCreatedAt(),
                deseados.stream().map(encontrados::get).sorted(Comparator.comparing(Rol::getCodigo))
                        .map(r -> new AdminUsuarioResponse.RolAsignado(r.getId(), r.getCodigo(), r.getNombre(), r.isActivo())).toList());
    }

    private Rol buscar(long id) {
        if (id <= 0) throw invalido();
        return roles.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "NOT_FOUND", "El rol no existe"));
    }
    private List<Permiso> permisosDe(Rol r) {
        return resolverPermisos(permisos.findAllById_RolId(r.getId()).stream()
                .map(v -> v.getId().getPermisoId()).collect(Collectors.toSet()));
    }
    private List<Permiso> resolverPermisos(Set<Long> ids) {
        List<Permiso> encontrados = ids.isEmpty() ? List.of() : catalogo.findAllById(ids);
        if (encontrados.size() != ids.size()) throw error(HttpStatus.NOT_FOUND, "NOT_FOUND", "Un permiso no existe");
        return encontrados.stream().sorted(Comparator.comparing(Permiso::getCodigo)).toList();
    }
    private static void exigirPersonalizado(Rol r) {
        if (r.isProtegido() || esAdmin(r) || RolBase.USUARIO.codigo().equals(r.getCodigo()))
            throw error(HttpStatus.CONFLICT, "ROL_PROTEGIDO", "No puede modificar un rol base");
    }
    private void exigirNoPropio(long actor, Rol r) {
        if (asignaciones.existsById(new UsuarioRolId(actor, r.getId())))
            throw prohibido("AUTO_MODIFICACION", "No puede modificar los privilegios de un rol propio");
    }
    private static void exigirDelegacion(SeguridadAdministrativa.Contexto ctx, List<Permiso> lista) {
        Set<String> reconocidos = Arrays.stream(PermisoCodigo.values()).map(PermisoCodigo::codigo).collect(Collectors.toSet());
        if (lista.stream().anyMatch(p -> !reconocidos.contains(p.getCodigo()) || !ctx.permisos().contains(p.getCodigo())))
            throw prohibido("DELEGACION_INSUFICIENTE", "No puede delegar permisos que no posee");
    }
    private static boolean esAdmin(Rol r) { return RolBase.ADMINISTRADOR.codigo().equals(r.getCodigo()); }
    private static Set<Long> ids(List<Long> lista) {
        if (lista == null || lista.stream().anyMatch(id -> id == null || id <= 0)) throw invalido();
        Set<Long> resultado = new TreeSet<>(lista);
        if (resultado.size() != lista.size()) throw invalido();
        return resultado;
    }
    private static List<Long> ordenados(Set<Long> ids) { return ids.stream().sorted().toList(); }
    private static String obligatorio(String v, int max) {
        if (v == null || v.isBlank() || v.length() > max) throw invalido();
        return v.strip();
    }
    private static String descripcion(String v) {
        if (v == null || v.isBlank()) return null;
        if (v.length() > 255) throw invalido();
        return v.strip();
    }
    private static Map<String, Object> estado(Rol r) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("codigo", r.getCodigo()); datos.put("nombre", r.getNombre());
        datos.put("descripcion", r.getDescripcion()); datos.put("activo", r.isActivo());
        return datos;
    }
    private static AdminPermisoResponse dto(Permiso p) {
        return new AdminPermisoResponse(p.getId(), p.getCodigo(), p.getNombre(), p.getDescripcion(), p.getModulo());
    }
    private static AdminRolResponse respuesta(Rol r, List<Permiso> lista) {
        return new AdminRolResponse(r.getId(), r.getCodigo(), r.getNombre(), r.getDescripcion(), r.isActivo(),
                r.isProtegido(), lista.stream().map(AdminRolService::dto).toList());
    }
    private void registrar(long actor, String accion, String tipo, long id,
            Map<String, Object> antes, Map<String, Object> despues, String motivo) {
        auditoria.save(new AuditoriaAcceso(actor, accion, tipo, id, antes, despues, motivo, ahora(), "ADMINISTRACION", "EXITOSO"));
    }
    private static LocalDateTime ahora() { return LocalDateTime.now(ZoneOffset.UTC); }
    private static AdministracionException invalido() { return error(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Datos invalidos"); }
    private static AdministracionException prohibido(String codigo, String mensaje) { return error(HttpStatus.FORBIDDEN, codigo, mensaje); }
    private static AdministracionException error(HttpStatus estado, String codigo, String mensaje) { return new AdministracionException(estado, codigo, mensaje); }
}
