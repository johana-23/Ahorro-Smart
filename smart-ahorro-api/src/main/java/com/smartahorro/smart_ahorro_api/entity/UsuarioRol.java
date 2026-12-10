package com.smartahorro.smart_ahorro_api.entity;

import java.time.LocalDateTime;
import java.util.Objects;
import jakarta.persistence.*;

@Entity
@Table(name = "usuario_rol")
public class UsuarioRol {
    @EmbeddedId
    private UsuarioRolId id;

    @Column(name = "fecha_asignacion", nullable = false, updatable = false)
    private LocalDateTime fechaAsignacion;

    protected UsuarioRol() {}

    public UsuarioRol(Long usuarioId, Long rolId, LocalDateTime fechaUtc) {
        this.id = new UsuarioRolId(usuarioId, rolId);
        this.fechaAsignacion = Objects.requireNonNull(fechaUtc);
    }

    public UsuarioRolId getId() { return id; }
    public LocalDateTime getFechaAsignacion() { return fechaAsignacion; }
}
