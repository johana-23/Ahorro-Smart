package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.entity.*;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import com.smartahorro.smart_ahorro_api.security.RolBase;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import jakarta.validation.Validator;
import java.nio.CharBuffer;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnNotWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Solo disponible en el contexto local sin servidor HTTP. */
@Service
@ConditionalOnNotWebApplication
public class AdministradorInicialService {
    private final UserRepository usuarios;
    private final RolRepository roles;
    private final UsuarioRolRepository asignaciones;
    private final RolPermisoRepository permisos;
    private final PermisoRepository catalogo;
    private final AuditoriaAccesoRepository auditoria;
    private final PasswordEncoder encoder;
    private final Validator validator;

    public AdministradorInicialService(UserRepository usuarios, RolRepository roles,
            UsuarioRolRepository asignaciones, RolPermisoRepository permisos,
            PermisoRepository catalogo, AuditoriaAccesoRepository auditoria,
            PasswordEncoder encoder, Validator validator) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.asignaciones = asignaciones;
        this.permisos = permisos;
        this.catalogo = catalogo;
        this.auditoria = auditoria;
        this.encoder = encoder;
        this.validator = validator;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long crear(String nombre, String correo, char[] clave) {
        if (nombre == null || correo == null || clave == null || clave.length < 12 || clave.length > 72)
            throw invalido();
        nombre = nombre.trim();
        correo = correo.trim().toLowerCase(Locale.ROOT);
        // Reutilizar las mismas restricciones de registro, incluyendo el limite bcrypt de bytes.
        if (!validator.validate(new RegisterRequest(nombre, correo, new String(clave))).isEmpty())
            throw invalido();
        Rol rol = roles.findByCodigoForUpdate(RolBase.ADMINISTRADOR.codigo())
                .filter(r -> r.isActivo() && r.isProtegido())
                .orElseThrow(AdministradorInicialService::configuracion);
        // No permitir un segundo bootstrap ni elevar una cuenta existente, incluso si esta inactiva.
        if (asignaciones.existsById_RolId(rol.getId()))
            throw new AdministracionException(HttpStatus.CONFLICT, "ADMINISTRADOR_YA_EXISTE",
                    "Ya existe una cuenta con el rol ADMINISTRADOR");
        Set<Long> ids = permisos.findAllById_RolId(rol.getId()).stream()
                .map(v -> v.getId().getPermisoId()).collect(Collectors.toSet());
        Set<String> esperados = Arrays.stream(PermisoCodigo.values()).map(PermisoCodigo::codigo)
                .filter(c -> c.startsWith("ADM_")).collect(Collectors.toSet());
        Set<String> actuales = catalogo.findAllById(ids).stream().map(Permiso::getCodigo)
                .collect(Collectors.toSet());
        if (ids.size() != esperados.size() || !actuales.equals(esperados)) throw configuracion();
        if (usuarios.findByEmail(correo).isPresent())
            throw new AdministracionException(HttpStatus.CONFLICT, "CORREO_EXISTENTE",
                    "Debe utilizar un correo de una cuenta nueva");
        long id = usuarios.saveAndFlush(new User(nombre, correo, encoder.encode(CharBuffer.wrap(clave)))).getId();
        LocalDateTime fecha = LocalDateTime.now(ZoneOffset.UTC);
        asignaciones.save(new UsuarioRol(id, rol.getId(), fecha));
        auditoria.save(new AuditoriaAcceso(null, "ADMINISTRADOR_INICIAL_CREADO", "USUARIO", id,
                null, Map.of("roles", List.of(RolBase.ADMINISTRADOR.codigo()), "activo", true),
                "Creacion inicial mediante consola local", fecha, "SISTEMA", "EXITOSO"));
        return id;
    }

    private static AdministracionException invalido() {
        return new AdministracionException(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS",
                "Nombre, correo o contrasena invalidos (clave de 12 a 72 caracteres y maximo 72 bytes UTF-8)");
    }

    private static AdministracionException configuracion() {
        return new AdministracionException(HttpStatus.SERVICE_UNAVAILABLE, "RBAC_NO_DISPONIBLE",
                "El rol administrativo inicial no coincide con el catalogo aprobado");
    }
}
