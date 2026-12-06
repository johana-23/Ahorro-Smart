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
@Table(name = "gasto")
public class Gasto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idgasto")
    private Long id;

    @Column(name = "descripcion", length = 200)
    private String descripcion;

    @Column(name = "monto", precision = 12, scale = 2, nullable = false)
    private BigDecimal monto;

    @Column(name = "fecha_gasto", nullable = false)
    private LocalDate fechaGasto;

    @Convert(converter = HoraMovimientoConverter.class)
    @Column(name = "hora_gasto", columnDefinition = "TIME(6)")
    private LocalTime horaGasto;

    @Column(name = "tipo_gasto", nullable = false)
    private String tipoGasto;

    @Column(name = "usuario_idusuario", nullable = false)
    private Long usuarioId;

    @Column(name = "categoria_idcategoria")
    private Long categoriaId;

    protected Gasto() {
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

    public LocalDate getFechaGasto() {
        return fechaGasto;
    }

    public String getTipoGasto() {
        return tipoGasto;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Long getCategoriaId() {
        return categoriaId;
    }

    public Gasto(Long usuarioId, BigDecimal monto, LocalDate fecha, LocalTime hora, String descripcion, String tipo, Long categoria) {
        this.usuarioId = usuarioId;
        actualizar(monto, fecha, hora, descripcion, tipo, categoria);
    }

    public void actualizar(BigDecimal monto, LocalDate fecha, LocalTime hora, String descripcion, String tipo, Long categoria) {
        this.monto = monto;
        this.fechaGasto = fecha;
        this.horaGasto = hora;
        this.descripcion = descripcion;
        this.tipoGasto = tipo;
        this.categoriaId = categoria;
    }
    public LocalTime getHoraGasto() { return horaGasto; }
    public void aclararHora(LocalTime hora) { this.horaGasto = hora; }
}
