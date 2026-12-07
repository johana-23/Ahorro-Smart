package com.smartahorro.smart_ahorro_api.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReporteAhorroRepository {
    private final JdbcTemplate jdbc;
    public ReporteAhorroRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record GrupoAporte(long metaId, String tipo, String tipoOrigen, long cantidad, BigDecimal monto) {}

    /** No se incluyen aportes posteriores al corte, ni de otros propietarios. */
    public List<GrupoAporte> agruparAportes(long usuario, LocalDate inicio, LocalDateTime corte) {
        return jdbc.query("""
            SELECT m.idmeta_ahorro, a.tipo_aporte, o.tipo_aporte, COUNT(*), SUM(a.monto)
            FROM meta_ahorro m JOIN aporte_meta a ON a.meta_ahorro_idmeta_ahorro=m.idmeta_ahorro
            LEFT JOIN aporte_meta o ON o.idaporte=a.aporte_origen_idaporte
              AND o.meta_ahorro_idmeta_ahorro=m.idmeta_ahorro
            WHERE m.usuario_idusuario=? AND a.fecha_aporte>=? AND a.fecha_aporte<=?
            GROUP BY m.idmeta_ahorro, a.tipo_aporte, o.tipo_aporte
            ORDER BY m.idmeta_ahorro, a.tipo_aporte, o.tipo_aporte
            """, (rs,n)->new GrupoAporte(rs.getLong(1),rs.getString(2),rs.getString(3),
                rs.getLong(4),rs.getBigDecimal(5)), usuario,inicio.atStartOfDay(),corte);
    }
}
