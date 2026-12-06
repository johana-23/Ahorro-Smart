package com.smartahorro.smart_ahorro_api.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import jakarta.persistence.Convert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ingreso")
public class Ingreso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idingreso")
    private Long id;

    @Column(name = "descripcion", length = 200)
    private String descripcion;

    @Column(name = "monto", precision = 12, scale = 2, nullable = false)
    private BigDecimal monto;

    @Column(name = "fecha_ingreso", nullable = false)
    private LocalDate fechaIngreso;

    @Convert(converter = HoraMovimientoConverter.class)
    @Column(name = "hora_ingreso", columnDefinition = "TIME(6)")
    private LocalTime horaIngreso;

    @Column(name = "origen_ingreso", length = 100)
    private String origenIngreso;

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

    public Ingreso(Long usuarioId, BigDecimal monto, LocalDate fecha, LocalTime hora, String descripcion, String origen) {
        this.usuarioId = usuarioId;
        actualizar(monto, fecha, hora, descripcion, origen);
    }

    public void actualizar(BigDecimal monto, LocalDate fecha, LocalTime hora, String descripcion, String origen) {
        this.monto = monto;
        this.fechaIngreso = fecha;
        this.horaIngreso = hora;
        this.descripcion = descripcion;
        this.origenIngreso = origen;
    }
    public LocalTime getHoraIngreso() { return horaIngreso; }
    public void aclararHora(LocalTime hora) { this.horaIngreso = hora; }
    public String getOrigenIngreso() { return origenIngreso; }
}
