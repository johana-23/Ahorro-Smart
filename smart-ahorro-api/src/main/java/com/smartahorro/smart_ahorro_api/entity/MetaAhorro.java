package com.smartahorro.smart_ahorro_api.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "meta_ahorro")
public class MetaAhorro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idmeta_ahorro")
    private Long id;

    @Column(name = "nombre_meta")
    private String nombreMeta;

    @Column(name = "monto_actual", precision = 12, scale = 2)
    private BigDecimal montoActual;

    @Column(name = "monto_objetivo", precision = 12, scale = 2)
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

    public MetaAhorro(Long usuarioId, String nombreMeta, BigDecimal montoObjetivo,
            BigDecimal ahorroInicial, LocalDate fechaInicio, Integer plazoMeses) {
        this.usuarioId = usuarioId;
        this.nombreMeta = nombreMeta;
        this.montoObjetivo = montoObjetivo;
        this.montoActual = ahorroInicial;
        this.fechaInicio = fechaInicio;
        this.plazoMeses = plazoMeses;
        this.estadoMeta = ahorroInicial.compareTo(montoObjetivo) >= 0 ? "cumplida" : "en_progreso";
    }

    /** No altera la fecha original ni el historial de dinero reservado. */
    public void actualizarDatos(String nombreMeta, BigDecimal montoObjetivo, Integer plazoMeses) {
        this.nombreMeta = nombreMeta;
        this.montoObjetivo = montoObjetivo;
        this.plazoMeses = plazoMeses;
        this.estadoMeta = montoActual.compareTo(montoObjetivo) >= 0 ? "cumplida" : "en_progreso";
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

    public void actualizarImagen(String referencia) {
        this.imagen = referencia;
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
                .divide(montoObjetivo, 2, RoundingMode.HALF_UP)
                .max(BigDecimal.ZERO)
                .min(BigDecimal.valueOf(100).setScale(2));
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

    /** Solo el servicio transaccional de aportes puede aplicar una reserva validada. */
    public void aplicarAporteValidado(BigDecimal nuevaReserva) {
        if (!"en_progreso".equals(estadoMeta) || nuevaReserva == null || montoActual == null
                || nuevaReserva.compareTo(montoActual) <= 0 || nuevaReserva.compareTo(montoObjetivo) > 0) {
            throw new IllegalStateException("Transición de reserva inválida");
        }
        montoActual = nuevaReserva.setScale(2, RoundingMode.UNNECESSARY);
        if (montoActual.compareTo(montoObjetivo) == 0) estadoMeta = "cumplida";
    }

    /** Cancelación explícita; la reserva solo disminuye por una devolución validada. */
    public void cancelarConReserva(BigDecimal reserva) {
        if (!"en_progreso".equals(estadoMeta) || reserva == null || montoActual == null
                || reserva.signum() < 0 || reserva.compareTo(montoActual) > 0) {
            throw new IllegalStateException("Cancelación de meta inválida");
        }
        montoActual = reserva.setScale(2, RoundingMode.UNNECESSARY);
        estadoMeta = "cancelada";
    }

    /** La devolución posterior de fondos retenidos no reactiva la meta. */
    public void aplicarDevolucionValidada(BigDecimal reserva) {
        if (!"cancelada".equals(estadoMeta) || reserva == null || montoActual == null
                || reserva.signum() < 0 || reserva.compareTo(montoActual) >= 0) {
            throw new IllegalStateException("Devolución de meta inválida");
        }
        montoActual = reserva.setScale(2, RoundingMode.UNNECESSARY);
    }

    /** Una corrección no cambia el estado cancelado ni reactiva planes anteriores. */
    public void aplicarCorreccionValidada(BigDecimal reserva) {
        if (reserva == null || reserva.signum() < 0 || montoActual == null || montoObjetivo == null
                || (reserva.compareTo(montoObjetivo) > 0 && reserva.compareTo(montoActual) > 0)) {
            throw new IllegalStateException("Corrección de reserva inválida");
        }
        montoActual = reserva.setScale(2, RoundingMode.UNNECESSARY);
        if (!"cancelada".equals(estadoMeta)) {
            estadoMeta = montoActual.compareTo(montoObjetivo) >= 0 ? "cumplida" : "en_progreso";
        }
    }

}
