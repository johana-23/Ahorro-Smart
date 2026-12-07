
package com.smartahorro.smart_ahorro_api.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "perfil")
public class Perfil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idperfil")
    private Long id;

    @Column(name = "ingresos_aproximados", precision = 12, scale = 2)
    private BigDecimal ingresosAproximados;

    @Column(name = "gastos_mensuales", precision = 12, scale = 2)
    private BigDecimal gastosMensuales;

    @Column(name = "compromisos_mensuales", precision = 12, scale = 2)
    private BigDecimal compromisosMensuales;

    @Column(name = "usuario_idusuario", nullable = false)
    private Long usuarioId;

    protected Perfil() {
    }

    public Perfil(Long usuarioId, BigDecimal ingresos, BigDecimal gastos) {
        this.usuarioId = usuarioId;
        actualizarEstimaciones(ingresos, gastos);
    }

    public void actualizarEstimaciones(BigDecimal ingresos, BigDecimal gastos) {
        this.ingresosAproximados = ingresos.setScale(2, java.math.RoundingMode.UNNECESSARY);
        this.gastosMensuales = gastos.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }

    // Un valor omitido conserva la declaración previa; cero es una declaración válida.
    public void actualizarCompromisos(BigDecimal compromisos) {
        if (compromisos != null) {
            this.compromisosMensuales = compromisos.setScale(2, java.math.RoundingMode.UNNECESSARY);
        }
    }

    public BigDecimal getCompromisosMensuales() {
        return compromisosMensuales;
    }

    public BigDecimal getDineroBolsilloEstimado() {
        return ingresosAproximados.subtract(gastosMensuales);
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
