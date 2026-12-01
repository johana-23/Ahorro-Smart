
package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;

@Entity
@Table(name = "planta_ahorro")
public class PlantaAhorro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idplanta")
    private Long id;

    @Column(name = "fecha_ultima_actividad")
    private LocalDateTime fechaUltimaActividad;

    @Column(name = "usuario_idusuario", nullable = false)
    private Long usuarioId;

    protected PlantaAhorro() {
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getFechaUltimaActividad() {
        return fechaUltimaActividad;
    }

    public PlantaAhorro(Long usuarioId, LocalDateTime fechaUltimaActividad) {
        this.usuarioId = usuarioId;
        this.fechaUltimaActividad = fechaUltimaActividad;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getEstadoPlanta() {
        if (fechaUltimaActividad == null) {
            return "necesita_agua";
        }

        long horas = Duration.between(
                fechaUltimaActividad,
                LocalDateTime.now()
        ).toHours();

        if (horas < 48) {
            return "floreciendo";
        }

        if (horas < 72) {
            return "marchitandose";
        }   

        return "necesita_agua";
    }

    public String getEmoji() {
        return switch (getEstadoPlanta()) {
            case "floreciendo" -> "🌱";
            case "marchitandose" -> "🥀";
            default -> "🍂";
        };
    }

    public String getMensaje() {
        return switch (getEstadoPlanta()) {
            case "floreciendo" ->
                    "¡Tu planta está floreciendo! Sigue así.";
            case "marchitandose" ->
                    "Tu planta se está marchitando, hazle un aporte.";
            default ->
                    "Tu planta necesita agua urgente — cuídala hoy.";
        };
    }
}
