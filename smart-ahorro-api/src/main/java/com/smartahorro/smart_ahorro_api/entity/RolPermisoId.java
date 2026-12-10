package com.smartahorro.smart_ahorro_api.entity;

import java.io.Serializable;
import java.util.Objects;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class RolPermisoId implements Serializable {
    private static final long serialVersionUID = 1L;

    @Column(name = "rol_id", nullable = false)
    private Long rolId;

    @Column(name = "permiso_id", nullable = false)
    private Long permisoId;

    protected RolPermisoId() {}

    public RolPermisoId(Long rolId, Long permisoId) {
        this.rolId = Objects.requireNonNull(rolId);
        this.permisoId = Objects.requireNonNull(permisoId);
    }

    public Long getRolId() { return rolId; }
    public Long getPermisoId() { return permisoId; }

    @Override
    public boolean equals(Object otro) {
        return this == otro || (otro instanceof RolPermisoId clave
                && Objects.equals(rolId, clave.rolId)
                && Objects.equals(permisoId, clave.permisoId));
    }

    @Override
    public int hashCode() { return Objects.hash(rolId, permisoId); }
}
