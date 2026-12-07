package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.dto.RegistroHistorialResponse;
import com.smartahorro.smart_ahorro_api.dto.FiltroHistorial;
import java.math.BigDecimal;
import com.smartahorro.smart_ahorro_api.dto.RegistroHistorialResponse.Fuente;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Fuente unificada del historial. Cada rama aplica la propiedad y el intervalo
 * antes de unir los resultados. No se consultan claves de idempotencia ni credenciales.
 */
@Repository
public class HistorialFinancieroRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public HistorialFinancieroRepository(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    // Las versiones se fechan por su inicio, no por una supuesta transición de estado.
    // El saldo inicial original se recupera del primer ajuste, aunque este sea posterior
    // al intervalo seleccionado. La fila de saldo guarda únicamente el monto vigente.
    private static final String REGISTROS = """
        SELECT 'INGRESO' AS fuente, i.idingreso AS id, 'ingreso' AS tipo,
               i.fecha_ingreso AS fecha, i.hora_ingreso AS hora,
               i.monto AS monto, i.descripcion AS descripcion, i.origen_ingreso AS origen_ingreso,
               NULL AS categoria_id, NULL AS categoria, NULL AS tipo_gasto,
               NULL AS meta_id, NULL AS meta_nombre, NULL AS aporte_origen_id,
               NULL AS tipo_aporte_origen, NULL AS cuota_id, NULL AS motivo,
               NULL AS monto_anterior, NULL AS monto_nuevo, NULL AS usuario_responsable_id,
               NULL AS monto_periodico, NULL AS frecuencia, NULL AS estado_plan_actual, NULL AS fecha_fin_plan
        FROM ingreso i
        WHERE i.usuario_idusuario = :usuario AND i.fecha_ingreso BETWEEN :inicio AND :fin
          AND (i.hora_ingreso IS NULL OR TIMESTAMP(i.fecha_ingreso,i.hora_ingreso) <= :corte)
        UNION ALL
        SELECT 'GASTO', g.idgasto, 'gasto', g.fecha_gasto, g.hora_gasto,
               g.monto, g.descripcion, NULL, g.categoria_idcategoria,
               COALESCE(c.nombre_categoria,'Sin clasificar'), g.tipo_gasto,
               NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL
        FROM gasto g LEFT JOIN categoria c ON c.idcategoria = g.categoria_idcategoria
        WHERE g.usuario_idusuario = :usuario AND g.fecha_gasto BETWEEN :inicio AND :fin
          AND (g.hora_gasto IS NULL OR TIMESTAMP(g.fecha_gasto,g.hora_gasto) <= :corte)
        UNION ALL
        SELECT 'APORTE', a.idaporte, a.tipo_aporte, DATE(a.fecha_aporte), TIME(a.fecha_aporte),
               a.monto, a.descripcion, NULL, NULL, NULL, NULL,
               m.idmeta_ahorro, m.nombre_meta, o.idaporte, o.tipo_aporte, q.idaporte_programado,
               a.motivo_ajuste, NULL, NULL, NULL, NULL, NULL, NULL, NULL
        FROM aporte_meta a JOIN meta_ahorro m ON m.idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
        LEFT JOIN aporte_meta o ON o.idaporte = a.aporte_origen_idaporte
            AND o.meta_ahorro_idmeta_ahorro = m.idmeta_ahorro
        LEFT JOIN aporte_programado q ON q.idaporte_programado = a.aporte_programado_idaporte_programado
            AND EXISTS (SELECT 1 FROM plan_ahorro p WHERE p.idplan = q.plan_ahorro_idplan
                        AND p.meta_ahorro_idmeta_ahorro = m.idmeta_ahorro)
        WHERE m.usuario_idusuario = :usuario AND a.fecha_aporte >= :desde AND a.fecha_aporte <= :corte
        UNION ALL
        SELECT 'PLAN', p.idplan, 'version_plan', p.fecha_inicio, NULL,
               NULL, NULL, NULL, NULL, NULL, NULL, m.idmeta_ahorro, m.nombre_meta,
               NULL, NULL, NULL, NULL, NULL, NULL, NULL,
               p.monto_aporte, p.frecuencia, p.estado_plan, p.fecha_fin
        FROM plan_ahorro p JOIN meta_ahorro m ON m.idmeta_ahorro = p.meta_ahorro_idmeta_ahorro
        WHERE m.usuario_idusuario = :usuario AND p.fecha_inicio BETWEEN :inicio AND :fin
        UNION ALL
        SELECT 'SALDO_INICIAL', s.idsaldo, 'saldo_inicial_disponible', s.fecha_referencia,
               CASE WHEN DATE(s.fecha_hora_referencia) = s.fecha_referencia THEN TIME(s.fecha_hora_referencia) ELSE NULL END,
               COALESCE((SELECT a.monto_anterior FROM ajuste_saldo_inicial a
                         WHERE a.saldo_inicial_usuario_idsaldo = s.idsaldo
                         ORDER BY a.fecha_ajuste, a.idajuste LIMIT 1), s.monto_inicial_vigente),
               NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL,
               NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL
        FROM saldo_inicial_usuario s
        WHERE s.usuario_idusuario = :usuario AND s.fecha_referencia BETWEEN :inicio AND :fin
          AND (s.fecha_hora_referencia IS NULL OR DATE(s.fecha_hora_referencia) <> s.fecha_referencia
               OR s.fecha_hora_referencia <= :corte)
        UNION ALL
        SELECT 'AJUSTE_SALDO_INICIAL', a.idajuste, 'ajuste_saldo_inicial', DATE(a.fecha_ajuste), TIME(a.fecha_ajuste),
               NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL,
               a.motivo, a.monto_anterior, a.monto_nuevo, a.usuario_responsable_id, NULL, NULL, NULL, NULL
        FROM ajuste_saldo_inicial a JOIN saldo_inicial_usuario s ON s.idsaldo = a.saldo_inicial_usuario_idsaldo
        WHERE s.usuario_idusuario = :usuario AND a.fecha_ajuste >= :desde AND a.fecha_ajuste <= :corte
        """;

    /** Conserva el contrato interno de T01. */
    public List<RegistroHistorialResponse> listar(long usuario, LocalDate inicio, LocalDateTime corte,
            int limite, long desplazamiento) {
        return listar(usuario, inicio, corte, FiltroHistorial.todos(), limite, desplazamiento);
    }

    // Los mismos predicados se usan en la página y las agregaciones, sin concatenar valores del cliente.
    private static final String FILTROS = """
        WHERE (:tipo IS NULL OR h.tipo = :tipo)
          AND (:categoriaId IS NULL OR (h.fuente = 'GASTO' AND h.categoria_id = :categoriaId))
          AND (:sinClasificar = 0 OR (h.fuente = 'GASTO' AND h.categoria_id IS NULL))
        """;

    private MapSqlParameterSource parametros(long usuario, LocalDate inicio, LocalDateTime corte,
            FiltroHistorial filtro) {
        if (usuario <= 0 || inicio == null || corte == null || inicio.getYear() < 1000
                || inicio.isAfter(corte.toLocalDate()) || corte.getYear() > 9999
                || corte.getNano() % 1000 != 0 || filtro == null) {
            throw MovimientoException.invalido("Intervalo de consulta del historial inválido.");
        }
        return new MapSqlParameterSource().addValue("usuario", usuario)
                .addValue("inicio", inicio).addValue("fin", corte.toLocalDate())
                .addValue("desde", inicio.atStartOfDay()).addValue("corte", corte)
                .addValue("tipo", filtro.tipo() == null ? null : filtro.tipo().valorSql(), java.sql.Types.VARCHAR)
                .addValue("categoriaId", filtro.categoriaId(), java.sql.Types.BIGINT)
                .addValue("sinClasificar", filtro.sinClasificar() ? 1 : 0);
    }

    public List<RegistroHistorialResponse> listar(long usuario, LocalDate inicio, LocalDateTime corte,
            FiltroHistorial filtro, int limite, long desplazamiento) {
        if (limite < 1 || limite > 50 || desplazamiento < 0 || desplazamiento > Integer.MAX_VALUE) {
            throw MovimientoException.invalido("Límites de consulta del historial inválidos.");
        }
        var parametros = parametros(usuario, inicio, corte, filtro)
                .addValue("limite", limite).addValue("desplazamiento", desplazamiento);
        return jdbc.query("SELECT h.* FROM (" + REGISTROS + ") h " + FILTROS + """
                ORDER BY h.fecha DESC, (h.hora IS NULL) ASC, h.hora DESC, h.fuente ASC, h.id DESC
                LIMIT :limite OFFSET :desplazamiento
                """, parametros, HistorialFinancieroRepository::leer);
    }

    /** Agregaciones del conjunto filtrado completo, sin LIMIT ni OFFSET. */
    public record Grupo(Fuente fuente, String tipo, String tipoAporteOrigen, long cantidad,
            BigDecimal monto, BigDecimal diferenciaAjustes, long sinHora) {}

    public List<Grupo> agrupar(long usuario, LocalDate inicio, LocalDateTime corte, FiltroHistorial filtro) {
        return jdbc.query("""
                SELECT h.fuente, h.tipo, h.tipo_aporte_origen, COUNT(*) AS cantidad,
                       COALESCE(SUM(h.monto),0) AS monto,
                       COALESCE(SUM(h.monto_nuevo-h.monto_anterior),0) AS diferencia,
                       SUM(CASE WHEN h.hora IS NULL AND h.fuente <> 'PLAN' THEN 1 ELSE 0 END) AS sin_hora
                FROM (""" + REGISTROS + ") h " + FILTROS + """
                GROUP BY h.fuente, h.tipo, h.tipo_aporte_origen
                """, parametros(usuario, inicio, corte, filtro), (rs, fila) -> new Grupo(
                Fuente.valueOf(rs.getString("fuente")), rs.getString("tipo"), rs.getString("tipo_aporte_origen"),
                rs.getLong("cantidad"), rs.getBigDecimal("monto"), rs.getBigDecimal("diferencia"),
                rs.getLong("sin_hora")));
    }

    private static RegistroHistorialResponse leer(ResultSet rs, int fila) throws SQLException {
        String hora = rs.getString("hora");
        return new RegistroHistorialResponse(Fuente.valueOf(rs.getString("fuente")), rs.getLong("id"),
                rs.getString("tipo"), rs.getObject("fecha", LocalDate.class),
                hora == null ? null : LocalTime.parse(hora), rs.getBigDecimal("monto"),
                rs.getString("descripcion"), rs.getString("origen_ingreso"),
                rs.getObject("categoria_id", Long.class), rs.getString("categoria"), rs.getString("tipo_gasto"),
                rs.getObject("meta_id", Long.class), rs.getString("meta_nombre"),
                rs.getObject("aporte_origen_id", Long.class), rs.getString("tipo_aporte_origen"),
                rs.getObject("cuota_id", Long.class), rs.getString("motivo"),
                rs.getBigDecimal("monto_anterior"), rs.getBigDecimal("monto_nuevo"),
                rs.getObject("usuario_responsable_id", Long.class), rs.getBigDecimal("monto_periodico"),
                rs.getString("frecuencia"), rs.getString("estado_plan_actual"),
                rs.getObject("fecha_fin_plan", LocalDate.class));
    }
}
