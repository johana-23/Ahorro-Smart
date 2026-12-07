
package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "aporte_meta")
public class AporteMeta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idaporte")
    private Long id;

    @Column(name = "meta_ahorro_idmeta_ahorro", nullable = false)
    private Long metaAhorroId;

    @Column(name = "aporte_programado_idaporte_programado")
    private Long aporteProgramadoId;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "fecha_aporte", nullable = false)
    private LocalDateTime fechaAporte;

    @Column(name = "tipo_aporte", nullable = false)
    private String tipoAporte;

    protected AporteMeta() {
    }

    public Long getId() {
        return id;
    }

    public Long getMetaAhorroId() {
        return metaAhorroId;
    }

    public Long getAporteProgramadoId() {
        return aporteProgramadoId;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public LocalDateTime getFechaAporte() {
        return fechaAporte;
    }

    public String getTipoAporte() {
        return tipoAporte;
    }
}
