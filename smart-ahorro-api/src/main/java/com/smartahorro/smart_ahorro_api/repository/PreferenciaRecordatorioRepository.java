package com.smartahorro.smart_ahorro_api.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class PreferenciaRecordatorioRepository {
    private final JdbcTemplate jdbc;

    public PreferenciaRecordatorioRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Preferencia(long usuarioId, boolean habilitado, String frecuencia,
            LocalTime horaPreferida, LocalDateTime fechaUltimaGeneracion) {}

    public Optional<Preferencia> consultar(long usuario) {
        return jdbc.query("""
                SELECT usuario_idusuario, habilitado, frecuencia, hora_preferida, fecha_ultima_generacion
                FROM preferencia_recordatorio WHERE usuario_idusuario = ?
                """, (rs, n) -> new Preferencia(rs.getLong("usuario_idusuario"),
                        rs.getBoolean("habilitado"), rs.getString("frecuencia"),
                        rs.getObject("hora_preferida", LocalTime.class),
                        rs.getObject("fecha_ultima_generacion", LocalDateTime.class)), usuario)
                .stream().findFirst();
    }

    /** Candidatos por lotes; las reglas finales se comprueban bajo el bloqueo del usuario.
     * Las alertas de cuotas no dependen de que exista una preferencia habilitada. */
    public List<Long> usuariosParaProcesar(long despuesDe, LocalDate hoy, int limite) {
        return jdbc.queryForList("""
                SELECT u.id FROM users u
                WHERE u.id > ? AND (
                    EXISTS (SELECT 1 FROM preferencia_recordatorio pr
                        WHERE pr.usuario_idusuario = u.id AND pr.habilitado = 1)
                    OR EXISTS (SELECT 1 FROM meta_ahorro m
                        JOIN plan_ahorro p ON p.meta_ahorro_idmeta_ahorro = m.idmeta_ahorro
                        JOIN aporte_programado c ON c.plan_ahorro_idplan = p.idplan
                        WHERE m.usuario_idusuario = u.id AND m.estado_meta = 'en_progreso'
                          AND p.estado_plan = 'activo' AND c.fecha_programada < ?))
                ORDER BY u.id LIMIT ?
                """, Long.class, despuesDe, hoy, limite);
    }

    /** Se llama en la misma transacción que registra el aviso; no altera la configuración. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarGeneracion(long usuario, LocalDateTime fecha) {
        int filas = jdbc.update("""
                UPDATE preferencia_recordatorio SET fecha_ultima_generacion = ?
                WHERE usuario_idusuario = ? AND habilitado = 1
                """, fecha, usuario);
        if (filas != 1) throw new IllegalStateException("No se pudo registrar la generación del recordatorio.");
    }

    /** Requiere el bloqueo del usuario en la transacción que llama. Nunca cambia la última generación. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void guardar(long usuario, boolean habilitado, String frecuencia, LocalTime hora, boolean nueva) {
        // TIME recibe texto HH:mm:ss, sin conversiones de zona horaria.
        String horaSql = hora.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
        int filas;
        if (nueva) {
            filas = jdbc.update("""
                    INSERT INTO preferencia_recordatorio
                        (usuario_idusuario, habilitado, frecuencia, hora_preferida, created_at, updated_at)
                    VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """, usuario, habilitado, frecuencia, horaSql);
        } else {
            filas = jdbc.update("""
                    UPDATE preferencia_recordatorio
                    SET habilitado = ?, frecuencia = ?, hora_preferida = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE usuario_idusuario = ?
                    """, habilitado, frecuencia, horaSql, usuario);
        }
        if (filas != 1) throw new IllegalStateException("No se pudo guardar la preferencia de recordatorios.");
    }
}
