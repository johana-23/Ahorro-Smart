
package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "ingreso")
public class Ingreso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idingreso")
    private Long id;

    @Column(name = "descripcion")
    private String descripcion;

    @Column(name = "monto", precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(name = "fecha_ingreso")
    private LocalDate fechaIngreso;

    @Column(name = "usuario_idusuario", nullable = false)
    private Long usuarioId;

    protected Ingreso() {
    }

    public Long getId() {
        return id;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public LocalDate getFechaIngreso() {
        return fechaIngreso;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }
}
