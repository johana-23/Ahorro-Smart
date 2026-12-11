package com.smartahorro.smart_ahorro_api.entity;

import java.io.Serializable;
import java.util.Objects;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class UsuarioRolId implements Serializable {
    private static final long serialVersionUID = 1L;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "rol_id", nullable = false)
    private Long rolId;

    protected UsuarioRolId() {}

    public UsuarioRolId(Long usuarioId, Long rolId) {
        this.usuarioId = Objects.requireNonNull(usuarioId);
        this.rolId = Objects.requireNonNull(rolId);
    }

    public Long getUsuarioId() { return usuarioId; }
    public Long getRolId() { return rolId; }

    @Override
    public boolean equals(Object otro) {
        return this == otro || (otro instanceof UsuarioRolId clave
                && Objects.equals(usuarioId, clave.usuarioId)
                && Objects.equals(rolId, clave.rolId));
    }

    @Override
    public int hashCode() { return Objects.hash(usuarioId, rolId); }
}
