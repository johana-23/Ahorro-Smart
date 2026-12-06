package com.smartahorro.smart_ahorro_api.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.smartahorro.smart_ahorro_api.dto.SaldoInicialResponse.Ajuste;

/** Operaciones sobre las tablas definitivas. La transacción la controla el servicio. */
@Repository
public class SaldoInicialRepository {
    private final JdbcTemplate jdbc;
    public SaldoInicialRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record Registro(long id, BigDecimal monto, LocalDate fecha, LocalDateTime fechaHora) {}

    public Optional<Registro> buscar(long usuarioId) {
        return jdbc.query("SELECT idsaldo, monto_inicial_vigente, fecha_referencia, fecha_hora_referencia "
                + "FROM saldo_inicial_usuario WHERE usuario_idusuario = ?",
                (rs, n) -> new Registro(rs.getLong(1), rs.getBigDecimal(2), rs.getObject(3, LocalDate.class),
                        rs.getObject(4, LocalDateTime.class)),
                usuarioId).stream().findFirst();
    }

    public void registrar(long usuarioId, BigDecimal monto, LocalDateTime ahora) {
        jdbc.update("""
                INSERT INTO saldo_inicial_usuario
                (usuario_idusuario, monto_inicial_vigente, fecha_referencia, fecha_hora_referencia, created_at, updated_at)
                VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, usuarioId, monto, ahora.toLocalDate(), ahora);
    }

    public void actualizar(long usuarioId, long saldoId, BigDecimal monto) {
        int filas = jdbc.update("""
                UPDATE saldo_inicial_usuario SET monto_inicial_vigente = ?, updated_at = CURRENT_TIMESTAMP
                WHERE idsaldo = ? AND usuario_idusuario = ?
                """, monto, saldoId, usuarioId);
        if (filas != 1) throw new IllegalStateException("No se pudo actualizar el saldo inicial");
    }

    public void registrarAjuste(long saldoId, long usuarioId, BigDecimal anterior,
            BigDecimal nuevo, String motivo, LocalDateTime ahora, String clave) {
        jdbc.update("""
                INSERT INTO ajuste_saldo_inicial (saldo_inicial_usuario_idsaldo, usuario_responsable_id,
                monto_anterior, monto_nuevo, motivo, fecha_ajuste, clave_idempotencia)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, saldoId, usuarioId, anterior, nuevo, motivo, ahora, clave);
    }

    private static final String AJUSTES = """
            SELECT a.idajuste, a.usuario_responsable_id, a.monto_anterior, a.monto_nuevo, a.motivo, a.fecha_ajuste
            FROM ajuste_saldo_inicial a
            JOIN saldo_inicial_usuario s ON s.idsaldo = a.saldo_inicial_usuario_idsaldo
            WHERE s.usuario_idusuario = ?
            """;

    public Optional<Ajuste> buscarAjuste(long usuarioId, String clave) {
        return jdbc.query(AJUSTES + " AND a.clave_idempotencia = ?",
                SaldoInicialRepository::mapear, usuarioId, clave).stream().findFirst();
    }

    public List<Ajuste> historial(long usuarioId) {
        return jdbc.query(AJUSTES + " ORDER BY a.fecha_ajuste DESC, a.idajuste DESC",
                SaldoInicialRepository::mapear, usuarioId);
    }

    private static Ajuste mapear(ResultSet rs, int fila) throws SQLException {
        return new Ajuste(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3), rs.getBigDecimal(4),
                rs.getString(5), rs.getObject(6, LocalDateTime.class));
    }
}
