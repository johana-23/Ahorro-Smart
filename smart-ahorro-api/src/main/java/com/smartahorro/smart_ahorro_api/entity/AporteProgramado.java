
package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "aporte_programado")
public class AporteProgramado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idaporte_programado")
    private Long id;

    @Column(name = "plan_ahorro_idplan", nullable = false)
    private Long planAhorroId;

    @Column(name = "fecha_programada", nullable = false)
    private LocalDate fechaProgramada;

    @Column(name = "monto_esperado", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoEsperado;

    @Column(name = "estado", nullable = false)
    private String estado;

    protected AporteProgramado() {
    }

    public Long getId() {
        return id;
    }

    public Long getPlanAhorroId() {
        return planAhorroId;
    }

    public LocalDate getFechaProgramada() {
        return fechaProgramada;
    }

    public BigDecimal getMontoEsperado() {
        return montoEsperado;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
    this.estado = estado;
}
}
