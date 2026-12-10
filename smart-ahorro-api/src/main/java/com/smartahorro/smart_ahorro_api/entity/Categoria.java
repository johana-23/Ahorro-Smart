package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "categoria")
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idcategoria")
    private Long id;

    @Column(name = "nombre_categoria", length = 50, nullable = false)
    private String nombreCategoria;

    @Column(name = "descripcion", length = 200)
    private String descripcion;

    @Column(name = "activa", nullable = false)
    private boolean activa = true;

    protected Categoria() {
    }

    public Categoria(String nombre, String descripcion) {
        actualizar(nombre, descripcion, true);
    }

    public void actualizar(String nombre, String descripcion, boolean activa) {
        this.nombreCategoria = nombre;
        this.descripcion = descripcion;
        this.activa = activa;
    }

    public boolean isActiva() {
        return activa;
    }

    public Long getId() {
        return id;
    }

    public String getNombreCategoria() {
        return nombreCategoria;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
