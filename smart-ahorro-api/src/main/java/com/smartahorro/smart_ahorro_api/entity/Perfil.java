
package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "perfil")
public class Perfil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idperfil")
    private Long id;

    @Column(name = "ingresos_aproximados", precision = 10, scale = 2)
    private BigDecimal ingresosAproximados;

    @Column(name = "gastos_mensuales", precision = 10, scale = 2)
    private BigDecimal gastosMensuales;

    @Column(name = "usuario_idusuario", nullable = false)
    private Long usuarioId;

    protected Perfil() {
    }

    public Long getId() {
        return id;
    }

    public BigDecimal getIngresosAproximados() {
        return ingresosAproximados;
    }

    public BigDecimal getGastosMensuales() {
        return gastosMensuales;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }
}
