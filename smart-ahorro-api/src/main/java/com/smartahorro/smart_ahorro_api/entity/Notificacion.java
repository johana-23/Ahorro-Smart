package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "notificacion")
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idnotificacion")
    private Long id;

    @Column(name = "usuario_idusuario", nullable = false)
    private Long usuarioId;

    @Column(name = "meta_ahorro_idmeta_ahorro")
    private Long metaId;

    @Column(name = "tipo", nullable = false, length = 30)
    private String tipo;

    @Column(name = "clave_evento", nullable = false, length = 120)
    private String claveEvento;

    @Column(name = "titulo", nullable = false)
    private String titulo;

    @Column(name = "mensaje", nullable = false, length = 500)
    private String mensaje;

    @Column(name = "monto_ahorrado", precision = 12, scale = 2)
    private BigDecimal montoAhorrado;

    @Column(name = "dias_empleados")
    private Integer diasEmpleados;

    @Column(name = "estado_cumplimiento", length = 30)
    private String estadoCumplimiento;

    @Column(name = "leida", nullable = false)
    private boolean leida;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    protected Notificacion() {
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public Long getMetaId() { return metaId; }
    public String getTipo() { return tipo; }
    public String getClaveEvento() { return claveEvento; }
    public String getTitulo() { return titulo; }
    public String getMensaje() { return mensaje; }
    public BigDecimal getMontoAhorrado() { return montoAhorrado; }
    public Integer getDiasEmpleados() { return diasEmpleados; }
    public String getEstadoCumplimiento() { return estadoCumplimiento; }
    public boolean isLeida() { return leida; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }

    public void marcarLeida() {
        this.leida = true;
    }
}
