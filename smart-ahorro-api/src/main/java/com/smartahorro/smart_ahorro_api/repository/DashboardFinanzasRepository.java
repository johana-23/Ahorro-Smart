package com.smartahorro.smart_ahorro_api.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Consultas agregadas sobre el esquema definitivo. No realiza escrituras. */
@Repository
public class DashboardFinanzasRepository {
    private final JdbcTemplate jdbc;
    public DashboardFinanzasRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record SaldoInicial(BigDecimal monto, LocalDate fecha, LocalDateTime fechaHora) {}
    public Optional<SaldoInicial> saldoInicial(long id) {
        return jdbc.query("SELECT monto_inicial_vigente, fecha_referencia, fecha_hora_referencia FROM saldo_inicial_usuario WHERE usuario_idusuario = ?",
                (rs, n) -> new SaldoInicial(rs.getBigDecimal(1), rs.getObject(2, LocalDate.class),
                        rs.getObject(3, LocalDateTime.class)), id).stream().findFirst();
    }
    public BigDecimal ingresos(long id, LocalDate inicio, LocalDate fin) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(monto),0) FROM ingreso WHERE usuario_idusuario = ? AND fecha_ingreso BETWEEN ? AND ?", BigDecimal.class, id, inicio, fin);
    }
    public BigDecimal gastos(long id, LocalDate inicio, LocalDate fin) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(monto),0) FROM gasto WHERE usuario_idusuario = ? AND fecha_gasto BETWEEN ? AND ?", BigDecimal.class, id, inicio, fin);
    }
    /** Un movimiento del día del corte sin hora no se puede clasificar sin inventar datos. */
    public boolean hayMovimientosSinHoraEnCorte(long id, LocalDate fecha) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM ingreso WHERE usuario_idusuario = ? AND fecha_ingreso = ? AND hora_ingreso IS NULL)
                OR EXISTS(SELECT 1 FROM gasto WHERE usuario_idusuario = ? AND fecha_gasto = ? AND hora_gasto IS NULL)
            """, Boolean.class, id, fecha, id, fecha));
    }
    public BigDecimal ingresosPosteriores(long id, LocalDateTime corte, LocalDateTime ahora) {
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(monto),0) FROM ingreso
            WHERE usuario_idusuario = ? AND fecha_ingreso BETWEEN ? AND ?
              AND ((hora_ingreso IS NULL AND fecha_ingreso > ?)
                OR (hora_ingreso IS NOT NULL AND TIMESTAMP(fecha_ingreso, hora_ingreso) > ?
                    AND TIMESTAMP(fecha_ingreso, hora_ingreso) <= ?))
            """, BigDecimal.class, id, corte.toLocalDate(), ahora.toLocalDate(), corte.toLocalDate(), corte, ahora);
    }
    public BigDecimal gastosPosteriores(long id, LocalDateTime corte, LocalDateTime ahora) {
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(monto),0) FROM gasto
            WHERE usuario_idusuario = ? AND fecha_gasto BETWEEN ? AND ?
              AND ((hora_gasto IS NULL AND fecha_gasto > ?)
                OR (hora_gasto IS NOT NULL AND TIMESTAMP(fecha_gasto, hora_gasto) > ?
                    AND TIMESTAMP(fecha_gasto, hora_gasto) <= ?))
            """, BigDecimal.class, id, corte.toLocalDate(), ahora.toLocalDate(), corte.toLocalDate(), corte, ahora);
    }
    public BigDecimal efectoAportes(long id, LocalDateTime inicio, LocalDateTime fin) {
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(CASE a.tipo_aporte
                WHEN 'normal' THEN -a.monto
                WHEN 'devolucion' THEN a.monto
                WHEN 'compensacion_devolucion' THEN -a.monto
                WHEN 'reversion_aporte' THEN CASE o.tipo_aporte
                    WHEN 'normal' THEN a.monto
                    WHEN 'devolucion' THEN -a.monto
                    WHEN 'compensacion_devolucion' THEN a.monto ELSE 0 END
                ELSE 0 END),0)
            FROM aporte_meta a JOIN meta_ahorro m ON m.idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
            LEFT JOIN aporte_meta o ON o.idaporte = a.aporte_origen_idaporte AND o.meta_ahorro_idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
            WHERE m.usuario_idusuario = ? AND a.fecha_aporte >= ? AND a.fecha_aporte <= ?
            """, BigDecimal.class, id, inicio, fin);
    }
    public BigDecimal reserva(long id) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(monto_actual),0) FROM meta_ahorro WHERE usuario_idusuario = ?", BigDecimal.class, id);
    }
    public long metasActivas(long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM meta_ahorro WHERE usuario_idusuario = ? AND estado_meta = 'en_progreso'", Long.class, id);
    }
    public Optional<LocalDateTime> ultimoAporte(long id, LocalDateTime ahora) {
        // Una reversión total invalida el aporte original; una parcial conserva su fecha.
        return jdbc.query("""
            SELECT MAX(a.fecha_aporte) AS ultima FROM aporte_meta a
            JOIN meta_ahorro m ON m.idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
            WHERE m.usuario_idusuario = ? AND m.estado_meta = 'en_progreso'
              AND a.tipo_aporte = 'normal' AND a.fecha_aporte <= ?
              AND a.monto > (SELECT COALESCE(SUM(r.monto),0) FROM aporte_meta r
                  WHERE r.aporte_origen_idaporte = a.idaporte
                  AND r.meta_ahorro_idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
                  AND r.tipo_aporte = 'reversion_aporte' AND r.fecha_aporte <= ?)
            """, (rs, n) -> rs.getObject("ultima", LocalDateTime.class), id, ahora, ahora).stream().filter(java.util.Objects::nonNull).findFirst();
    }
}
