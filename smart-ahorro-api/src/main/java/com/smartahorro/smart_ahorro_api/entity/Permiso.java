package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;

/** Catalogo sembrado por SQL; no se crean permisos arbitrarios desde la interfaz. */
@Entity
@Table(name = "permiso")
public class Permiso {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idpermiso")
    private Long id;

    @Column(name = "codigo", nullable = false, length = 80, unique = true, updatable = false)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "descripcion", nullable = false, length = 255)
    private String descripcion;

    @Column(name = "modulo", nullable = false, length = 50)
    private String modulo;

    protected Permiso() {}

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public String getModulo() { return modulo; }
}
