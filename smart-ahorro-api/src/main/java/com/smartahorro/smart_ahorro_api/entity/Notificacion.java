
package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notificacion")
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idnotificacion")
    private Long id;

    @Column(name = "mensaje")
    private String mensaje;

    @Column(name = "tipo_notificacion")
    private String tipoNotificacion;

    @Column(name = "fecha_envio")
    private LocalDateTime fechaEnvio;

    @Column(name = "estado")
    private String estado;

    @Column(name = "usuario_idusuario", nullable = false)
    private Long usuarioId;

    @Column(name = "clave_deduplicacion", length = 120)
    private String claveDeduplicacion;

    public Notificacion(long usuarioId, String mensaje, String tipoNotificacion,
            LocalDateTime fechaEnvio, String claveDeduplicacion) {
        this.usuarioId = usuarioId;
        this.mensaje = mensaje;
        this.tipoNotificacion = tipoNotificacion;
        this.fechaEnvio = fechaEnvio;
        this.claveDeduplicacion = claveDeduplicacion;
        this.estado = "no_leida";
    }

    public void marcarLeida() {
        this.estado = "leida";
    }

    protected Notificacion() {
    }

    public Long getId() {
        return id;
    }

    public String getMensaje() {
        return mensaje;
    }

    public String getTipoNotificacion() {
        return tipoNotificacion;
    }

    public LocalDateTime getFechaEnvio() {
        return fechaEnvio;
    }

    public String getEstado() {
        return estado;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }
}
