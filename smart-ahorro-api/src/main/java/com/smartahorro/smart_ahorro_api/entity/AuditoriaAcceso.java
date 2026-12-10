package com.smartahorro.smart_ahorro_api.entity;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Registro de solo insercion/consulta en la aplicacion. No almacenar secretos en los detalles. */
@Entity
@Immutable
@Table(name = "auditoria_acceso")
public class AuditoriaAcceso {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idauditoria")
    private Long id;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "accion", nullable = false, length = 60)
    private String accion;

    @Column(name = "objetivo_tipo", nullable = false, length = 40)
    private String objetivoTipo;

    @Column(name = "objetivo_id", nullable = false)
    private Long objetivoId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "antes", columnDefinition = "json")
    private Map<String, Object> antes;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "despues", columnDefinition = "json")
    private Map<String, Object> despues;

    @Column(name = "motivo", length = 255)
    private String motivo;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    @Column(name = "origen", nullable = false, length = 20)
    private String origen;

    @Column(name = "resultado", nullable = false, length = 20)
    private String resultado;

    protected AuditoriaAcceso() {}

    // El servicio de auditoria sera responsable de filtrar datos y participar en la transaccion.
    public AuditoriaAcceso(Long actorId, String accion, String objetivoTipo, Long objetivoId,
                           Map<String, Object> antes, Map<String, Object> despues, String motivo,
                           LocalDateTime fechaUtc, String origen, String resultado) {
        this.actorId = actorId;
        this.accion = Objects.requireNonNull(accion);
        this.objetivoTipo = Objects.requireNonNull(objetivoTipo);
        this.objetivoId = Objects.requireNonNull(objetivoId);
        this.antes = antes == null ? null : new java.util.LinkedHashMap<>(antes);
        this.despues = despues == null ? null : new java.util.LinkedHashMap<>(despues);
        this.motivo = motivo;
        this.fecha = Objects.requireNonNull(fechaUtc);
        this.origen = Objects.requireNonNull(origen);
        this.resultado = Objects.requireNonNull(resultado);
    }

    public Long getId() { return id; }
    public Long getActorId() { return actorId; }
    public String getAccion() { return accion; }
    public String getObjetivoTipo() { return objetivoTipo; }
    public Long getObjetivoId() { return objetivoId; }
    public Map<String, Object> getAntes() { return antes == null ? null : java.util.Collections.unmodifiableMap(antes); }
    public Map<String, Object> getDespues() { return despues == null ? null : java.util.Collections.unmodifiableMap(despues); }
    public String getMotivo() { return motivo; }
    public LocalDateTime getFecha() { return fecha; }
    public String getOrigen() { return origen; }
    public String getResultado() { return resultado; }
}
