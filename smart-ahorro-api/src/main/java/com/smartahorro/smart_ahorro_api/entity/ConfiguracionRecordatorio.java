package com.smartahorro.smart_ahorro_api.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "configuracion_recordatorio")
public class ConfiguracionRecordatorio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idconfiguracion")
    private Long id;

    @Column(name = "usuario_idusuario", nullable = false, unique = true)
    private Long usuarioId;

    @Column(name = "activo", nullable = false)
    private boolean activo;

    /** DIARIA, SEMANAL o MENSUAL. */
    @Column(name = "frecuencia", nullable = false, length = 10)
    private String frecuencia;

    /** 1 = lunes ... 7 = domingo (solo SEMANAL). */
    @Column(name = "dia_semana", nullable = false)
    private int diaSemana;

    /** 1..28 (solo MENSUAL). */
    @Column(name = "dia_mes", nullable = false)
    private int diaMes;

    /** Hora del día, 0..23 (hora de Bogotá). */
    @Column(name = "hora", nullable = false)
    private int hora;

    protected ConfiguracionRecordatorio() {
    }

    public ConfiguracionRecordatorio(Long usuarioId, boolean activo, String frecuencia,
                                     int diaSemana, int diaMes, int hora) {
        this.usuarioId = usuarioId;
        actualizar(activo, frecuencia, diaSemana, diaMes, hora);
    }

    public void actualizar(boolean activo, String frecuencia, int diaSemana, int diaMes, int hora) {
        this.activo = activo;
        this.frecuencia = frecuencia;
        this.diaSemana = diaSemana;
        this.diaMes = diaMes;
        this.hora = hora;
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public boolean isActivo() { return activo; }
    public String getFrecuencia() { return frecuencia; }
    public int getDiaSemana() { return diaSemana; }
    public int getDiaMes() { return diaMes; }
    public int getHora() { return hora; }
}
