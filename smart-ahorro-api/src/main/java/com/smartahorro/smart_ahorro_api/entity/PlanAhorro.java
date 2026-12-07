
package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "plan_ahorro")
public class PlanAhorro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idplan")
    private Long id;

    @Column(name = "meta_ahorro_idmeta_ahorro", nullable = false)
    private Long metaAhorroId;

    @Column(name = "monto_aporte", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoAporte;

    @Column(name = "frecuencia", nullable = false)
    private String frecuencia;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin")
    private LocalDate fechaFin;

    @Column(name = "estado_plan", nullable = false)
    private String estadoPlan;

    protected PlanAhorro() {
    }

    public Long getId() {
        return id;
    }

    public Long getMetaAhorroId() {
        return metaAhorroId;
    }

    public BigDecimal getMontoAporte() {
        return montoAporte;
    }

    public String getFrecuencia() {
        return frecuencia;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public LocalDate getFechaFin() {
        return fechaFin;
    }

    public String getEstadoPlan() {
        return estadoPlan;
    }
}
