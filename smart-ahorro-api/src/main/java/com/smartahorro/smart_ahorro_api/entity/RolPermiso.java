package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "rol_permiso")
public class RolPermiso {
    @EmbeddedId
    private RolPermisoId id;

    protected RolPermiso() {}

    public RolPermiso(Long rolId, Long permisoId) {
        this.id = new RolPermisoId(rolId, permisoId);
    }

    public RolPermisoId getId() { return id; }
}
