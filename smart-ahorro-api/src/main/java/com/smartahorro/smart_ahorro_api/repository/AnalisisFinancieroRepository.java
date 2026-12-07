package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.math.BigDecimal;
import java.sql.Statement;
import java.sql.Types;
import java.time.temporal.ChronoUnit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class AnalisisFinancieroRepository {
    private static final BigDecimal MAXIMO = new BigDecimal("9999999999.99");
    private final JdbcTemplate jdbc;

    public AnalisisFinancieroRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Instantánea de los indicadores contemplados por el esquema; no guarda el prompt. */
    @Transactional(propagation = Propagation.MANDATORY)
    public long registrar(AnalisisFinancieroResponse r) {
        BigDecimal capacidad = r.contextoActual().capacidadAhorro().capacidadMensual();
        // SUM puede superar el rango individual DECIMAL(12,2); no truncar ni saturar valores.
        verificarMonto(r.ingresos()); verificarMonto(r.gastos());
        verificarMonto(r.gastosFijos()); verificarMonto(r.gastosVariables());
        if (capacidad != null) verificarMonto(capacidad);
        var claves = new GeneratedKeyHolder();
        int filas = jdbc.update(con -> {
            var ps = con.prepareStatement("""
                INSERT INTO analisis_financiero(usuario_idusuario, fecha_inicio_periodo,
                    fecha_fin_periodo, total_ingresos, total_gastos, gastos_fijos,
                    gastos_variables, capacidad_ahorro, fecha_analisis)
                VALUES (?,?,?,?,?,?,?,?,?)
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, r.usuarioId());
            ps.setObject(2, r.inicio());
            ps.setObject(3, r.fin());
            ps.setBigDecimal(4, r.ingresos());
            ps.setBigDecimal(5, r.gastos());
            ps.setBigDecimal(6, r.gastosFijos());
            ps.setBigDecimal(7, r.gastosVariables());
            if (capacidad == null) ps.setNull(8, Types.DECIMAL);
            else ps.setBigDecimal(8, capacidad);
            // La columna existente es DATETIME (precisión de segundos).
            ps.setObject(9, r.contextoActual().consultadoEn().truncatedTo(ChronoUnit.SECONDS));
            return ps;
        }, claves);
        if (filas != 1 || claves.getKey() == null) throw new IllegalStateException("No se pudo registrar el análisis financiero");
        return claves.getKey().longValue();
    }

    private static void verificarMonto(BigDecimal monto) {
        if (monto == null || monto.abs().compareTo(MAXIMO) > 0 || monto.stripTrailingZeros().scale() > 2) {
            throw MovimientoException.conflicto("ANALISIS_FUERA_RANGO",
                    "Los montos del análisis exceden la precisión admitida para guardar la instantánea.");
        }
    }
}
