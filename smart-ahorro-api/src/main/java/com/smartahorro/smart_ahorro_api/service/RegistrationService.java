package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.entity.Rol;
import com.smartahorro.smart_ahorro_api.entity.UsuarioRol;
import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import com.smartahorro.smart_ahorro_api.repository.RolRepository;
import com.smartahorro.smart_ahorro_api.repository.UsuarioRolRepository;
import com.smartahorro.smart_ahorro_api.repository.AuditoriaAccesoRepository;
import com.smartahorro.smart_ahorro_api.security.RolBase;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class RegistrationService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final RolRepository roles;
    private final UsuarioRolRepository asignaciones;
    private final AuditoriaAccesoRepository auditoria;

    public RegistrationService(UserRepository users, PasswordEncoder encoder, RolRepository roles,
                               UsuarioRolRepository asignaciones, AuditoriaAccesoRepository auditoria) {
        this.users = users;
        this.encoder = encoder;
        this.roles = roles;
        this.asignaciones = asignaciones;
        this.auditoria = auditoria;
    }
    @Transactional
    public Long register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        if (users.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Correo ya registrado");
        }
        // El rol base es inmutable por diseno. No aceptar roles del cliente.
        Rol rolUsuario = roles.findByCodigo(RolBase.USUARIO.codigo())
                .filter(rol -> rol.isActivo() && rol.isProtegido())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Registro temporalmente no disponible"));
        try {
            Long id = users.saveAndFlush(new User(request.name().trim(), email,
                    encoder.encode(request.password()))).getId();
            LocalDateTime fecha = LocalDateTime.now(ZoneOffset.UTC);
            asignaciones.save(new UsuarioRol(id, rolUsuario.getId(), fecha));
            auditoria.save(new AuditoriaAcceso(null, "ROL_INICIAL_ASIGNADO", "USUARIO", id,
                    Map.of("roles", List.of()), Map.of("roles", List.of(RolBase.USUARIO.codigo())),
                    "Registro publico", fecha, "SISTEMA", "EXITOSO"));
            // Cuenta, rol y auditoria se confirman o se revierten juntos.
            return id;
        } catch (DataIntegrityViolationException e) {
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof java.sql.SQLException sql && sql.getErrorCode() == 1062
                        && sql.getMessage() != null && sql.getMessage().contains("users_email_unique")) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Correo ya registrado", e);
                }
            }
            throw e;
        }
    }
}
