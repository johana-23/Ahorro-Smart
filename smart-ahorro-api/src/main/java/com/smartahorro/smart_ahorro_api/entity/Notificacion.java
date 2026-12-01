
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
