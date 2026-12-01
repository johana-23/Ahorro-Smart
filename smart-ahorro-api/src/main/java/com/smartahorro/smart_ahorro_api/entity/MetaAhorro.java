
package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "meta_ahorro")
public class MetaAhorro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idmeta_ahorro")
    private Long id;

    @Column(name = "nombre_meta")
    private String nombreMeta;

    @Column(name = "monto_actual", precision = 10, scale = 2)
    private BigDecimal montoActual;

    @Column(name = "monto_objetivo", precision = 10, scale = 2)
    private BigDecimal montoObjetivo;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "plazo_meses")
    private Integer plazoMeses;

    @Column(name = "estado_meta")
    private String estadoMeta;

    @Column(name = "imagen")
    private String imagen;

    @Column(name = "usuario_idusuario", nullable = false)
    private Long usuarioId;

    protected MetaAhorro() {
    }

    public Long getId() {
        return id;
    }

    public String getNombreMeta() {
        return nombreMeta;
    }

    public BigDecimal getMontoActual() {
        return montoActual;
    }

    public BigDecimal getMontoObjetivo() {
        return montoObjetivo;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public Integer getPlazoMeses() {
        return plazoMeses;
    }

    public String getEstadoMeta() {
        return estadoMeta;
    }

    public String getImagen() {
        return imagen;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public BigDecimal getProgreso() {
        if (montoObjetivo == null
                || montoObjetivo.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal actual = montoActual != null
                ? montoActual : BigDecimal.ZERO;

        return actual
                .multiply(BigDecimal.valueOf(100))
                .divide(montoObjetivo, 2, RoundingMode.HALF_UP);
    }

    public LocalDate getFechaLimite() {
        if (fechaInicio == null || plazoMeses == null) {
            return null;
        }

        return fechaInicio.plusMonths(plazoMeses);
    }

    public BigDecimal getAhorroPeriodico() {
        if (montoObjetivo == null) {
            return BigDecimal.ZERO;
        }

        LocalDate fechaLimite = getFechaLimite();

        if (fechaLimite == null) {
            return BigDecimal.ZERO;
        }

        long mesesRestantes = ChronoUnit.MONTHS.between(
                LocalDate.now(), fechaLimite
        );

        mesesRestantes = Math.max(mesesRestantes, 1);

        BigDecimal actual = montoActual != null
                ? montoActual : BigDecimal.ZERO;

        BigDecimal restante = montoObjetivo.subtract(actual)
                .max(BigDecimal.ZERO);

        return restante.divide(
                BigDecimal.valueOf(mesesRestantes),
                2,
                RoundingMode.HALF_UP
        );
    }
}
