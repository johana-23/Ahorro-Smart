package com.smartahorro.smart_ahorro_api.entity;

import java.time.LocalDateTime;
import java.util.Objects;
import jakarta.persistence.*;

@Entity
@Table(name = "rol")
public class Rol {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idrol")
    private Long id;

    @Column(name = "codigo", nullable = false, length = 50, unique = true, updatable = false)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "protegido", nullable = false, updatable = false)
    private boolean protegido;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Rol() {}

    // Los roles protegidos se crean exclusivamente mediante el SQL de instalacion/migracion.
    // La capa de servicio debera validar codigo, nombre, privilegios y fechas UTC.
    public Rol(String codigo, String nombre, String descripcion, LocalDateTime fechaUtc) {
        this.codigo = Objects.requireNonNull(codigo);
        this.nombre = Objects.requireNonNull(nombre);
        this.descripcion = descripcion;
        this.createdAt = Objects.requireNonNull(fechaUtc);
        this.updatedAt = fechaUtc;
    }

    public void actualizar(String nombre, String descripcion, boolean activo, LocalDateTime fechaUtc) {
        if (protegido) throw new IllegalStateException("Rol protegido");
        this.nombre = Objects.requireNonNull(nombre);
        this.descripcion = descripcion;
        this.activo = activo;
        this.updatedAt = Objects.requireNonNull(fechaUtc);
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public boolean isActivo() { return activo; }
    public boolean isProtegido() { return protegido; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
