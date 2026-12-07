package com.smartahorro.smart_ahorro_api.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Agregados de movimientos reales del usuario; no incluye transferencias a metas. */
@Repository
public class AnalisisPeriodoRepository {
    private final JdbcTemplate jdbc;

    public AnalisisPeriodoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Ingresos(BigDecimal total, long cantidad, long sinHora) {}
    public record Gastos(BigDecimal total, long cantidad, BigDecimal fijos,
            BigDecimal variables, BigDecimal sinClasificar, long cantidadSinClasificar, long sinHora) {}

    public Ingresos ingresos(long usuarioId, LocalDate inicio, LocalDateTime corte) {
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(monto), 0), COUNT(*),
                   COUNT(CASE WHEN hora_ingreso IS NULL THEN 1 END)
            FROM ingreso
            WHERE usuario_idusuario = ? AND fecha_ingreso BETWEEN ? AND ?
              AND (hora_ingreso IS NULL OR TIMESTAMP(fecha_ingreso, hora_ingreso) <= ?)
            """, (rs, n) -> new Ingresos(rs.getBigDecimal(1), rs.getLong(2), rs.getLong(3)),
                usuarioId, inicio, corte.toLocalDate(), corte);
    }

    public Gastos gastos(long usuarioId, LocalDate inicio, LocalDateTime corte) {
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(monto), 0), COUNT(*),
                   COALESCE(SUM(CASE WHEN tipo_gasto = 'fijo' THEN monto ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN tipo_gasto = 'variable' THEN monto ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN categoria_idcategoria IS NULL THEN monto ELSE 0 END), 0),
                   COUNT(CASE WHEN categoria_idcategoria IS NULL THEN 1 END),
                   COUNT(CASE WHEN hora_gasto IS NULL THEN 1 END)
            FROM gasto
            WHERE usuario_idusuario = ? AND fecha_gasto BETWEEN ? AND ?
              AND (hora_gasto IS NULL OR TIMESTAMP(fecha_gasto, hora_gasto) <= ?)
            """, (rs, n) -> new Gastos(rs.getBigDecimal(1), rs.getLong(2), rs.getBigDecimal(3),
                rs.getBigDecimal(4), rs.getBigDecimal(5), rs.getLong(6), rs.getLong(7)),
                usuarioId, inicio, corte.toLocalDate(), corte);
    }
    /** Distribución de los mismos gastos efectivos empleados en el resumen del período. */
    public record CategoriaGastos(Long categoriaId, String nombre, BigDecimal total, long cantidad,
            BigDecimal fijos, BigDecimal variables, long diasConGastos, long diasConGastosVariables) {}

    public List<CategoriaGastos> categorias(long usuarioId, LocalDate inicio, LocalDateTime corte) {
        return jdbc.query("""
            SELECT g.categoria_idcategoria AS categoria_id,
                   COALESCE(c.nombre_categoria, 'Sin clasificar') AS nombre,
                   SUM(g.monto) AS total, COUNT(*) AS cantidad,
                   SUM(CASE WHEN g.tipo_gasto = 'fijo' THEN g.monto ELSE 0 END) AS fijos,
                   SUM(CASE WHEN g.tipo_gasto = 'variable' THEN g.monto ELSE 0 END) AS variables,
                   COUNT(DISTINCT g.fecha_gasto) AS dias,
                   COUNT(DISTINCT CASE WHEN g.tipo_gasto = 'variable' THEN g.fecha_gasto END) AS dias_variables
            FROM gasto g
            LEFT JOIN categoria c ON c.idcategoria = g.categoria_idcategoria
            WHERE g.usuario_idusuario = ? AND g.fecha_gasto BETWEEN ? AND ?
              AND (g.hora_gasto IS NULL OR TIMESTAMP(g.fecha_gasto, g.hora_gasto) <= ?)
            GROUP BY g.categoria_idcategoria, c.nombre_categoria
            ORDER BY total DESC, g.categoria_idcategoria IS NULL, g.categoria_idcategoria
            """, (rs, n) -> new CategoriaGastos(rs.getObject("categoria_id", Long.class),
                rs.getString("nombre"), rs.getBigDecimal("total"), rs.getLong("cantidad"),
                rs.getBigDecimal("fijos"), rs.getBigDecimal("variables"), rs.getLong("dias"),
                rs.getLong("dias_variables")), usuarioId, inicio, corte.toLocalDate(), corte);
    }
    /** Agregados por mes calendario, con exactamente el mismo corte del análisis. */
    public record MesMovimiento(int mes, BigDecimal total, long cantidad) {}

    public List<MesMovimiento> ingresosPorMes(long usuarioId, LocalDate inicio, LocalDateTime corte) {
        return jdbc.query("""
            SELECT EXTRACT(YEAR_MONTH FROM fecha_ingreso) AS mes, SUM(monto) AS total, COUNT(*) AS cantidad
            FROM ingreso
            WHERE usuario_idusuario = ? AND fecha_ingreso BETWEEN ? AND ?
              AND (hora_ingreso IS NULL OR TIMESTAMP(fecha_ingreso, hora_ingreso) <= ?)
            GROUP BY mes ORDER BY mes
            """, (rs, n) -> new MesMovimiento(rs.getInt("mes"), rs.getBigDecimal("total"), rs.getLong("cantidad")),
                usuarioId, inicio, corte.toLocalDate(), corte);
    }

    public List<MesMovimiento> gastosPorMes(long usuarioId, LocalDate inicio, LocalDateTime corte) {
        return jdbc.query("""
            SELECT EXTRACT(YEAR_MONTH FROM fecha_gasto) AS mes, SUM(monto) AS total, COUNT(*) AS cantidad
            FROM gasto
            WHERE usuario_idusuario = ? AND fecha_gasto BETWEEN ? AND ?
              AND (hora_gasto IS NULL OR TIMESTAMP(fecha_gasto, hora_gasto) <= ?)
            GROUP BY mes ORDER BY mes
            """, (rs, n) -> new MesMovimiento(rs.getInt("mes"), rs.getBigDecimal("total"), rs.getLong("cantidad")),
                usuarioId, inicio, corte.toLocalDate(), corte);
    }
}
