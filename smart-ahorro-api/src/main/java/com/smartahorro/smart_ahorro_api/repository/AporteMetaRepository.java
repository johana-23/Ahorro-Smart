package com.smartahorro.smart_ahorro_api.repository;

import java.math.BigDecimal;
import java.sql.Statement;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.service.ReglasAportes;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Historial de aportes de una meta. Las correcciones son nuevos registros auditables. */
@Repository
public class AporteMetaRepository {
    private final JdbcTemplate jdbc;

    public AporteMetaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Solo dentro de la transacción de creación de la meta. No es un aporte nuevo. */
    public void registrarSaldoInicial(long metaId, BigDecimal monto, LocalDateTime ahora) {
        int filas = jdbc.update("""
            INSERT INTO aporte_meta (meta_ahorro_idmeta_ahorro, monto, fecha_aporte,
                descripcion, tipo_aporte, created_at, updated_at)
            VALUES (?, ?, ?, 'Ahorro inicial declarado', 'saldo_inicial', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            """, metaId, monto, ahora);
        if (filas != 1) throw new IllegalStateException("No se registró el ahorro inicial");
    }

    public record Registro(long id, long metaId, Long cuotaId, BigDecimal monto,
            LocalDateTime fecha, String descripcion, String tipo, Long origenId,
            String tipoOrigen, String motivo) {}

    private static final String SELECT_APORTE = """
        SELECT a.idaporte, a.meta_ahorro_idmeta_ahorro, a.aporte_programado_idaporte_programado,
               a.monto, a.fecha_aporte, a.descripcion, a.tipo_aporte, a.aporte_origen_idaporte,
               o.tipo_aporte AS tipo_origen, a.motivo_ajuste
        FROM aporte_meta a
        JOIN meta_ahorro m ON m.idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
        LEFT JOIN aporte_meta o ON o.idaporte = a.aporte_origen_idaporte
             AND o.meta_ahorro_idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
        """;

    private static Registro leer(java.sql.ResultSet rs, int fila) throws java.sql.SQLException {
        return new Registro(rs.getLong("idaporte"), rs.getLong("meta_ahorro_idmeta_ahorro"),
                rs.getObject("aporte_programado_idaporte_programado", Long.class),
                rs.getBigDecimal("monto"), rs.getObject("fecha_aporte", LocalDateTime.class),
                rs.getString("descripcion"), rs.getString("tipo_aporte"),
                rs.getObject("aporte_origen_idaporte", Long.class), rs.getString("tipo_origen"),
                rs.getString("motivo_ajuste"));
    }

    /** El servicio verificará primero la existencia y propiedad de la meta. */
    public List<Registro> historial(long usuario, long metaId, int page, int size) {
        var pagina = MovimientoFinancieroService.pagina(page, size);
        return jdbc.query(SELECT_APORTE + """
            WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ?
            ORDER BY a.fecha_aporte DESC, a.idaporte DESC LIMIT ? OFFSET ?
            """, AporteMetaRepository::leer, usuario, metaId, pagina.getPageSize(), pagina.getOffset());
    }

    public long contarPorMeta(long usuario, long metaId) {
        return jdbc.queryForObject("""
            SELECT COUNT(*) FROM aporte_meta a
            JOIN meta_ahorro m ON m.idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
            WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ?
            """, Long.class, usuario, metaId);
    }

    public Optional<Registro> buscar(long usuario, long aporteId) {
        return jdbc.query(SELECT_APORTE + " WHERE m.usuario_idusuario = ? AND a.idaporte = ?",
                AporteMetaRepository::leer, usuario, aporteId).stream().findFirst();
    }

    /** La clave es un SHA-256 de usuario y UUID normalizado; no contiene datos del formulario. */
    public Optional<Registro> buscarPorClave(long usuario, String clave) {
        return jdbc.query(SELECT_APORTE + " WHERE m.usuario_idusuario = ? AND a.clave_idempotencia = ?",
                AporteMetaRepository::leer, usuario, clave).stream().findFirst();
    }

    /** Recalcula la reserva sin cargar el historial en una lista. No presume que
     * monto_actual sea correcto. Un registro futuro o referencia inválida bloquea escrituras.
     */
    public ReglasAportes.Efectos reservaVerificada(long usuario, long metaId, LocalDateTime ahora) {
        BigDecimal[] suma = {new BigDecimal("0.00"), new BigDecimal("0.00")};
        jdbc.query(SELECT_APORTE + " WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    var a = leer(rs, 0);
                    if (a.fecha() == null || a.fecha().isAfter(ahora)) {
                        throw MovimientoException.conflicto("RESERVA_INCONSISTENTE", "El historial contiene un aporte futuro o sin fecha.");
                    }
                    if (("compensacion_devolucion".equals(a.tipo()) && !"devolucion".equals(a.tipoOrigen()))
                            || ("reversion_aporte".equals(a.tipo()) && a.tipoOrigen() == null)) {
                        throw MovimientoException.conflicto("RESERVA_INCONSISTENTE", "El historial contiene referencias inválidas.");
                    }
                    var efecto = ReglasAportes.efectos(a.tipo(), a.tipoOrigen(), a.monto());
                    suma[0] = suma[0].add(efecto.inicial());
                    suma[1] = suma[1].add(efecto.nuevosNetos());
                }, usuario, metaId);
        if (suma[0].signum() < 0 || suma[1].signum() < 0) {
            throw MovimientoException.conflicto("RESERVA_INCONSISTENTE", "El historial contiene una reserva negativa.");
        }
        return new ReglasAportes.Efectos(suma[0], suma[1]);
    }

    /** Aporte libre o vinculado a una cuota validada. El servicio obtiene primero el bloqueo
     * del usuario y verifica disponibilidad e idempotencia. No actualiza la meta aquí.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long registrarNormal(long usuario, long metaId, BigDecimal monto, LocalDateTime ahora,
            String descripcion, String clave, Long cuotaId) {
        var claves = new GeneratedKeyHolder();
        int filas = jdbc.update(con -> {
            var ps = con.prepareStatement("""
                INSERT INTO aporte_meta (meta_ahorro_idmeta_ahorro, monto, fecha_aporte,
                    descripcion, tipo_aporte, clave_idempotencia, aporte_programado_idaporte_programado,
                    created_at, updated_at)
                SELECT m.idmeta_ahorro, ?, ?, ?, 'normal', ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM meta_ahorro m WHERE m.idmeta_ahorro = ? AND m.usuario_idusuario = ?
                    AND m.estado_meta = 'en_progreso'
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setBigDecimal(1, monto);
            ps.setObject(2, ahora);
            ps.setString(3, descripcion);
            ps.setString(4, clave);
            if (cuotaId == null) ps.setNull(5, java.sql.Types.BIGINT);
            else ps.setLong(5, cuotaId);
            ps.setLong(6, metaId);
            ps.setLong(7, usuario);
            return ps;
        }, claves);
        if (filas != 1 || claves.getKey() == null) throw new IllegalStateException("No se registró el aporte normal");
        return claves.getKey().longValue();
    }

    /** Efecto neto de esta meta sobre el disponible según el mismo corte de Movimientos. */
    public BigDecimal efectoDisponibleMeta(long usuario, long metaId,
            MovimientoFinancieroService.Estado estado) {
        BigDecimal[] suma = {new BigDecimal("0.00")};
        jdbc.query(SELECT_APORTE + " WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    var a = leer(rs, 0);
                    var efecto = ReglasAportes.efectoDisponible(estado,
                            ReglasAportes.efectos(a.tipo(), a.tipoOrigen(), a.monto()), a.fecha());
                    if (efecto == null) throw MovimientoException.conflicto("SALDO_NO_CALCULABLE",
                            "No se puede verificar el origen temporal de la reserva.");
                    suma[0] = suma[0].add(efecto);
                }, usuario, metaId);
        return suma[0];
    }

    /** Devolución agregada de aportes netos de una meta. Su referencia es la propia meta,
     * no un aporte original arbitrario. No modifica las cuotas históricas. */
    @Transactional(propagation = Propagation.MANDATORY)
    public long registrarDevolucion(long usuario, long metaId, BigDecimal monto,
            LocalDateTime ahora, String motivo, String clave) {
        var claves = new GeneratedKeyHolder();
        int filas = jdbc.update(con -> {
            var ps = con.prepareStatement("""
                INSERT INTO aporte_meta (meta_ahorro_idmeta_ahorro, monto, fecha_aporte,
                    descripcion, tipo_aporte, motivo_ajuste, clave_idempotencia, created_at, updated_at)
                SELECT m.idmeta_ahorro, ?, ?, 'Devolución de aportes netos', 'devolucion', ?, ?,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM meta_ahorro m WHERE m.idmeta_ahorro = ? AND m.usuario_idusuario = ?
                    AND m.estado_meta IN ('en_progreso','cancelada')
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setBigDecimal(1, monto);
            ps.setObject(2, ahora);
            ps.setString(3, motivo);
            ps.setString(4, clave);
            ps.setLong(5, metaId);
            ps.setLong(6, usuario);
            return ps;
        }, claves);
        if (filas != 1 || claves.getKey() == null) throw new IllegalStateException("No se registró la devolución");
        return claves.getKey().longValue();
    }

    /** Total de correcciones directas del origen, sin modificarlo. Bajo bloqueo del usuario. */
    public BigDecimal montoCorregido(long usuario, long metaId, long origenId) {
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(a.monto),0) FROM aporte_meta a
            JOIN meta_ahorro m ON m.idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
            WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ? AND a.aporte_origen_idaporte = ?
                AND a.tipo_aporte IN ('reversion_aporte','compensacion_devolucion')
            """, BigDecimal.class, usuario, metaId, origenId);
    }

    public Optional<Long> origenInicial(long usuario, long metaId) {
        return jdbc.query("""
            SELECT a.idaporte FROM aporte_meta a JOIN meta_ahorro m
                ON m.idmeta_ahorro = a.meta_ahorro_idmeta_ahorro
            WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ? AND a.tipo_aporte = 'saldo_inicial'
            ORDER BY a.idaporte LIMIT 1
            """, (rs, n) -> rs.getLong(1), usuario, metaId).stream().findFirst();
    }

    /** El servicio valida el origen, los importes, el corte y la reserva antes de insertar. */
    @Transactional(propagation = Propagation.MANDATORY)
    public long registrarCorreccion(long usuario, long metaId, String tipo, BigDecimal monto,
            LocalDateTime ahora, String motivo, String clave, Long origenId, Long cuotaId) {
        if (!List.of("reversion_aporte", "compensacion_devolucion", "ajuste_inicial_aumento",
                "ajuste_inicial_disminucion").contains(tipo)) throw new IllegalArgumentException("Tipo de corrección inválido");
        var claves = new GeneratedKeyHolder();
        int filas = jdbc.update(con -> {
            var ps = con.prepareStatement("""
                INSERT INTO aporte_meta (meta_ahorro_idmeta_ahorro, monto, fecha_aporte,
                    tipo_aporte, motivo_ajuste, clave_idempotencia, aporte_origen_idaporte,
                    aporte_programado_idaporte_programado, created_at, updated_at)
                SELECT m.idmeta_ahorro, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM meta_ahorro m WHERE m.idmeta_ahorro = ? AND m.usuario_idusuario = ?
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setBigDecimal(1, monto); ps.setObject(2, ahora); ps.setString(3, tipo);
            ps.setString(4, motivo); ps.setString(5, clave);
            if (origenId == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, origenId);
            if (cuotaId == null) ps.setNull(7, java.sql.Types.BIGINT); else ps.setLong(7, cuotaId);
            ps.setLong(8, metaId); ps.setLong(9, usuario);
            return ps;
        }, claves);
        if (filas != 1 || claves.getKey() == null) throw new IllegalStateException("No se registró la corrección");
        return claves.getKey().longValue();
    }

}
