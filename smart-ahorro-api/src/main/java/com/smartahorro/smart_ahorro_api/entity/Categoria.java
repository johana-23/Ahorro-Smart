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

    protected Categoria() {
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
