package com.smartahorro.smart_ahorro_api.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Calendario;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistencia y consultas de planificación. Las cuotas no son movimientos de dinero. */
@Repository
public class PlanAhorroRepository {
    private final JdbcTemplate jdbc;

    public PlanAhorroRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Crédito neto de una cuota: solo normales y sus reversiones directas.
     * Aliases c y m; parámetros: corte de reversión y corte de aporte. */
    private static final String CREDITO_CUOTA = """
        COALESCE((
        SELECT SUM(GREATEST(a.monto - COALESCE((
        SELECT SUM(r.monto) FROM aporte_meta r
        WHERE r.aporte_origen_idaporte = a.idaporte
        AND r.meta_ahorro_idmeta_ahorro = m.idmeta_ahorro
        AND r.tipo_aporte = 'reversion_aporte'
        AND r.fecha_aporte <= ?
        ), 0), 0))
        FROM aporte_meta a
        WHERE a.aporte_programado_idaporte_programado = c.idaporte_programado
        AND a.meta_ahorro_idmeta_ahorro = m.idmeta_ahorro
        AND a.tipo_aporte = 'normal' AND a.fecha_aporte <= ?
        ), 0)
        """;

    public record Compromiso(LocalDate fecha, BigDecimal pendiente) {}

    /** Cuotas pendientes de otros planes activos. El crédito de una cuota proviene de
     * aportes normales vinculados y de sus reversiones; no del ahorro inicial.
     * No se resta una cuota satisfecha otra vez como compromiso futuro.
     * La meta evaluada queda excluida porque su nuevo plan reemplazaría al anterior.
     */
    public List<Compromiso> compromisosOtrosPlanes(long usuario, long metaId,
            LocalDate limite, LocalDateTime ahora) {
        return jdbc.query("""
            SELECT c.fecha_programada,
                   GREATEST(c.monto_esperado - %s, 0) AS pendiente
            FROM aporte_programado c
            JOIN plan_ahorro p ON p.idplan = c.plan_ahorro_idplan
            JOIN meta_ahorro m ON m.idmeta_ahorro = p.meta_ahorro_idmeta_ahorro
            WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro <> ?
              AND p.estado_plan = 'activo' AND m.estado_meta = 'en_progreso'
              AND c.fecha_programada <= ?
            ORDER BY c.fecha_programada, c.idaporte_programado
            """.formatted(CREDITO_CUOTA), (rs, n) -> new Compromiso(rs.getObject("fecha_programada", LocalDate.class),
                    rs.getBigDecimal("pendiente")), ahora, ahora, usuario, metaId, limite)
                .stream().filter(c -> c.pendiente().signum() > 0).toList();
    }

    public record Plan(long id, long metaId, BigDecimal montoSugerido,
            String frecuenciaSugerida, BigDecimal montoAporte, String frecuencia,
            LocalDate fechaInicio, LocalDate fechaFin, BigDecimal capacidadEvaluada, String estado) {}

    public record CuotaPersistida(long id, long planId, LocalDate fecha,
            BigDecimal montoEsperado, String estado, BigDecimal montoRegistrado, BigDecimal montoPendiente) {}

    private static final String SELECT_PLAN = """
        SELECT p.idplan, p.meta_ahorro_idmeta_ahorro, p.monto_sugerido,
               p.frecuencia_sugerida, p.monto_aporte, p.frecuencia, p.fecha_inicio,
               p.fecha_fin, p.capacidad_ahorro_evaluada, p.estado_plan
        FROM plan_ahorro p JOIN meta_ahorro m ON m.idmeta_ahorro = p.meta_ahorro_idmeta_ahorro
        """;

    private static Plan leerPlan(java.sql.ResultSet rs, int fila) throws java.sql.SQLException {
        return new Plan(rs.getLong("idplan"), rs.getLong("meta_ahorro_idmeta_ahorro"),
                rs.getBigDecimal("monto_sugerido"), rs.getString("frecuencia_sugerida"),
                rs.getBigDecimal("monto_aporte"), rs.getString("frecuencia"),
                rs.getObject("fecha_inicio", LocalDate.class), rs.getObject("fecha_fin", LocalDate.class),
                rs.getBigDecimal("capacidad_ahorro_evaluada"), rs.getString("estado_plan"));
    }

    public List<Plan> listarPorMeta(long usuario, long metaId) {
        return jdbc.query(SELECT_PLAN + " WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ? ORDER BY p.idplan DESC",
                PlanAhorroRepository::leerPlan, usuario, metaId);
    }

    /** Versiones de todos los planes propios; no altera el historial. */
    public List<Plan> listarPorUsuario(long usuario) {
        return jdbc.query(SELECT_PLAN + " WHERE m.usuario_idusuario = ? ORDER BY m.idmeta_ahorro, p.idplan DESC",
                PlanAhorroRepository::leerPlan, usuario);
    }

    public record ResumenCuotasReporte(long planId, long cantidad, BigDecimal programado,
            BigDecimal credito, BigDecimal pendiente, long vencidasActivas, BigDecimal pendienteVencidoActivo) {}

    /** Fechas programadas del período, con crédito neto evaluado al instante actual.
     * Reutiliza exactamente CREDITO_CUOTA a través de SELECT_CUMPLIMIENTO. */
    public List<ResumenCuotasReporte> resumirCuotasReporte(long usuario, LocalDate inicio,
            LocalDate fin, LocalDateTime ahora) {
        return jdbc.query("""
            SELECT plan_ahorro_idplan, COUNT(*), SUM(monto_esperado), SUM(registrado),
                   SUM(GREATEST(monto_esperado-registrado,0)),
                   SUM(CASE WHEN estado_plan='activo' AND estado_meta='en_progreso'
                      AND fecha_programada<? AND monto_esperado>registrado THEN 1 ELSE 0 END),
                   SUM(CASE WHEN estado_plan='activo' AND estado_meta='en_progreso'
                      AND fecha_programada<? THEN GREATEST(monto_esperado-registrado,0) ELSE 0 END)
            FROM (
            """ + SELECT_CUMPLIMIENTO + """
              WHERE m.usuario_idusuario=? AND c.fecha_programada BETWEEN ? AND ?
            ) cuotas_reporte GROUP BY plan_ahorro_idplan ORDER BY plan_ahorro_idplan
            """, (rs,n)->new ResumenCuotasReporte(rs.getLong(1),rs.getLong(2),rs.getBigDecimal(3),
                rs.getBigDecimal(4),rs.getBigDecimal(5),rs.getLong(6),rs.getBigDecimal(7)),
                ahora.toLocalDate(),ahora.toLocalDate(),ahora,ahora,usuario,inicio,fin);
    }

    public Optional<Plan> buscar(long usuario, long planId) {
        return jdbc.query(SELECT_PLAN + " WHERE m.usuario_idusuario = ? AND p.idplan = ?",
                PlanAhorroRepository::leerPlan, usuario, planId).stream().findFirst();
    }

    public record CumplimientoCuota(long id, long planId, long metaId, LocalDate fecha,
            BigDecimal montoEsperado, String estadoPersistido, String estadoPlan,
            String estadoMeta, BigDecimal montoRegistrado) {
        public BigDecimal montoPendiente() { return montoEsperado.subtract(montoRegistrado).max(BigDecimal.ZERO); }
        public String estadoAl(LocalDate hoy) {
            if (montoPendiente().signum() == 0) return "cumplido";
            if (fecha.isBefore(hoy)) return "vencido";
            return montoRegistrado.signum() > 0 ? "parcial" : "pendiente";
        }
        public CuotaPersistida detalle(LocalDate hoy) {
            // La consulta no escribe ni hace avanzar el estado histórico de un plan inactivo.
            return new CuotaPersistida(id, planId, fecha, montoEsperado,
                    "activo".equals(estadoPlan) ? estadoAl(hoy) : estadoPersistido,
                    montoRegistrado, montoPendiente());
        }
    }

    private static final String SELECT_CUMPLIMIENTO = """
        SELECT c.idaporte_programado, c.plan_ahorro_idplan, m.idmeta_ahorro,
               c.fecha_programada, c.monto_esperado, c.estado, p.estado_plan, m.estado_meta,
               %s AS registrado
        FROM aporte_programado c
        JOIN plan_ahorro p ON p.idplan = c.plan_ahorro_idplan
        JOIN meta_ahorro m ON m.idmeta_ahorro = p.meta_ahorro_idmeta_ahorro
        """.formatted(CREDITO_CUOTA);

    private static CumplimientoCuota leerCumplimiento(java.sql.ResultSet rs, int fila) throws java.sql.SQLException {
        return new CumplimientoCuota(rs.getLong(1), rs.getLong(2), rs.getLong(3),
                rs.getObject(4, LocalDate.class), rs.getBigDecimal(5), rs.getString(6),
                rs.getString(7), rs.getString(8), rs.getBigDecimal(9));
    }

    public Optional<CumplimientoCuota> buscarCuota(long usuario, long cuotaId, LocalDateTime ahora) {
        return jdbc.query(SELECT_CUMPLIMIENTO + " WHERE m.usuario_idusuario = ? AND c.idaporte_programado = ?",
                PlanAhorroRepository::leerCumplimiento, ahora, ahora, usuario, cuotaId).stream().findFirst();
    }

    /** Cuotas de planes activos cuyo día de vencimiento ya terminó en Colombia.
     * Reutiliza el crédito neto real; no utiliza el estado persistido como fuente del saldo. */
    public List<CumplimientoCuota> cuotasVencidasActivas(long usuario, LocalDateTime ahora) {
        return jdbc.query(SELECT_CUMPLIMIENTO + """
            WHERE m.usuario_idusuario = ? AND m.estado_meta = 'en_progreso'
              AND p.estado_plan = 'activo' AND c.fecha_programada < ?
            ORDER BY c.fecha_programada, c.idaporte_programado
            """, PlanAhorroRepository::leerCumplimiento, ahora, ahora, usuario, ahora.toLocalDate())
                .stream().filter(c -> c.montoPendiente().signum() > 0).toList();
    }

    public List<CuotaPersistida> cuotas(long usuario, long planId) {
        return cuotas(usuario, planId, com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService.ahora());
    }

    public List<CuotaPersistida> cuotas(long usuario, long planId, LocalDateTime ahora) {
        return jdbc.query(SELECT_CUMPLIMIENTO + """
            WHERE m.usuario_idusuario = ? AND p.idplan = ?
            ORDER BY c.fecha_programada, c.idaporte_programado
            """, PlanAhorroRepository::leerCumplimiento, ahora, ahora, usuario, planId)
                .stream().map(c -> c.detalle(ahora.toLocalDate())).toList();
    }

    /** Solo dentro de la transacción del aporte, bajo el bloqueo del usuario.
     * Actualiza exclusivamente el estado de la cuota vinculada; no modifica montos ni fechas. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void actualizarCumplimientoCuota(long usuario, long cuotaId, LocalDateTime ahora) {
        var cuota = buscarCuota(usuario, cuotaId, ahora).orElseThrow(MovimientoException::noEncontrado);
        if (!"activo".equals(cuota.estadoPlan()) || cuota.montoRegistrado().compareTo(cuota.montoEsperado()) > 0) {
            throw MovimientoException.conflicto("CUOTA_INCONSISTENTE", "La cuota no puede actualizarse.");
        }
        String estado = cuota.estadoAl(ahora.toLocalDate());
        if (estado.equals(cuota.estadoPersistido())) return;
        int filas = jdbc.update("""
            UPDATE aporte_programado c JOIN plan_ahorro p ON p.idplan = c.plan_ahorro_idplan
            JOIN meta_ahorro m ON m.idmeta_ahorro = p.meta_ahorro_idmeta_ahorro
            SET c.estado = ?, c.updated_at = CURRENT_TIMESTAMP
            WHERE c.idaporte_programado = ? AND m.usuario_idusuario = ? AND p.estado_plan = 'activo'
            """, estado, cuotaId, usuario);
        if (filas != 1) throw new IllegalStateException("No se actualizó el cumplimiento de la cuota");
    }

    /** Solo desde un servicio transaccional que haya bloqueado al usuario y recalculado
     * la propuesta. No cambia estados de planes anteriores. fecha_fin conserva el
     * límite planificado de esta versión, no la fecha de una transición posterior.
     * Las decisiones sobre viabilidad y sustitución pertenecen al servicio de T04.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long crearConCuotas(long usuario, long metaId, BigDecimal sugerido,
            Frecuencia frecuenciaSugerida, BigDecimal capacidad, Calendario calendario) {
        if (calendario == null || calendario.cuotas().isEmpty()
                || calendario.aporteEvaluado().signum() <= 0) {
            throw MovimientoException.invalido("El plan debe contener cuotas positivas.");
        }
        // La base actual tiene DECIMAL(12,2). No truncar una evaluación fuera de rango.
        if (capacidad != null && capacidad.abs().compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw MovimientoException.invalido("La capacidad evaluada excede la precisión del plan.");
        }
        var claves = new GeneratedKeyHolder();
        int filas = jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                INSERT INTO plan_ahorro (meta_ahorro_idmeta_ahorro, monto_sugerido,
                    frecuencia_sugerida, monto_aporte, frecuencia, fecha_inicio, fecha_fin,
                    capacidad_ahorro_evaluada, estado_plan, created_at, updated_at)
                SELECT m.idmeta_ahorro, ?, ?, ?, ?, ?, ?, ?, 'activo', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM meta_ahorro m
                WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ? AND m.estado_meta = 'en_progreso'
                  AND NOT EXISTS (SELECT 1 FROM plan_ahorro p
                     WHERE p.meta_ahorro_idmeta_ahorro = m.idmeta_ahorro AND p.estado_plan = 'activo')
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setBigDecimal(1, sugerido);
            if (frecuenciaSugerida == null) ps.setNull(2, Types.VARCHAR);
            else ps.setString(2, frecuenciaSugerida.name());
            ps.setBigDecimal(3, calendario.aporteEvaluado());
            ps.setString(4, calendario.frecuencia().name());
            ps.setDate(5, Date.valueOf(calendario.inicio()));
            ps.setDate(6, Date.valueOf(calendario.limite()));
            ps.setBigDecimal(7, capacidad);
            ps.setLong(8, usuario);
            ps.setLong(9, metaId);
            return ps;
        }, claves);
        if (filas != 1) {
            throw MovimientoException.conflicto("PLAN_NO_CREABLE", "La meta no está disponible para crear un plan o ya tiene uno activo.");
        }
        Number clave = claves.getKey();
        if (clave == null) throw new IllegalStateException("No se obtuvo el identificador del plan");
        long planId = clave.longValue();
        var cuotas = calendario.cuotas();
        LocalDate anterior = null;
        BigDecimal suma = BigDecimal.ZERO;
        for (var cuota : cuotas) {
            if (cuota.montoEsperado().signum() <= 0
                    || cuota.fecha().isBefore(calendario.inicio()) || cuota.fecha().isAfter(calendario.limite())
                    || (anterior != null && !cuota.fecha().isAfter(anterior))) {
                throw MovimientoException.invalido("Calendario de cuotas inválido.");
            }
            anterior = cuota.fecha();
            suma = suma.add(cuota.montoEsperado());
        }
        if (suma.compareTo(calendario.totalProgramado()) != 0
                || suma.compareTo(calendario.montoPendiente()) > 0) {
            throw MovimientoException.invalido("El total de cuotas no coincide con el calendario.");
        }
        int[][] resultados = jdbc.batchUpdate("""
            INSERT INTO aporte_programado (plan_ahorro_idplan, fecha_programada,
                monto_esperado, estado, created_at, updated_at)
            VALUES (?, ?, ?, 'pendiente', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            """, cuotas, 100, (ps, cuota) -> {
            ps.setLong(1, planId);
            ps.setDate(2, Date.valueOf(cuota.fecha()));
            ps.setBigDecimal(3, cuota.montoEsperado());
        });
        int cantidad = 0;
        for (int[] lote : resultados) {
            for (int resultado : lote) {
                if (resultado != 1 && resultado != Statement.SUCCESS_NO_INFO) {
                    throw new IllegalStateException("No se registró una cuota del plan");
                }
                cantidad++;
            }
        }
        if (cantidad != cuotas.size()) throw new IllegalStateException("Calendario incompleto");
        return planId;
    }
    /** Solo bajo el bloqueo del propietario. No modifica cuotas ni fechas históricas. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void cambiarEstadoActivo(long usuario, long planId, String destino) {
        if (!"pausado".equals(destino) && !"finalizado".equals(destino)) {
            throw MovimientoException.invalido("Transición de plan inválida.");
        }
        int filas = jdbc.update("""
            UPDATE plan_ahorro p JOIN meta_ahorro m ON m.idmeta_ahorro = p.meta_ahorro_idmeta_ahorro
            SET p.estado_plan = ?, p.updated_at = CURRENT_TIMESTAMP
            WHERE m.usuario_idusuario = ? AND p.idplan = ? AND p.estado_plan = 'activo'
            """, destino, usuario, planId);
        if (filas != 1) {
            throw MovimientoException.conflicto("PLAN_NO_ACTIVO", "El plan ya no está activo.");
        }
    }

    /** La meta alcanzó el objetivo por una transferencia real. Conserva sus cuotas
     * originales; no afirma que todas se hayan pagado. Solo bajo el bloqueo del usuario.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void cumplirActivoPorMeta(long usuario, long metaId) {
        int filas = jdbc.update("""
            UPDATE plan_ahorro p JOIN meta_ahorro m ON m.idmeta_ahorro = p.meta_ahorro_idmeta_ahorro
            SET p.estado_plan = 'cumplido', p.updated_at = CURRENT_TIMESTAMP
            WHERE m.usuario_idusuario = ? AND m.idmeta_ahorro = ? AND m.estado_meta = 'cumplida'
              AND p.estado_plan = 'activo'
            """, usuario, metaId);
        if (filas > 1) throw MovimientoException.conflicto("PLANES_ACTIVOS_INCONSISTENTES", "La meta tiene más de un plan activo.");
    }


    /** Una reversión explícita corrige el cumplimiento de la cuota original incluso
     * en un plan histórico, pero jamás cambia el estado del plan ni sus fechas/importes. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void corregirCumplimientoCuota(long usuario, long cuotaId, LocalDateTime ahora) {
        var cuota = buscarCuota(usuario, cuotaId, ahora).orElseThrow(MovimientoException::noEncontrado);
        if (cuota.montoRegistrado().signum() < 0 || cuota.montoRegistrado().compareTo(cuota.montoEsperado()) > 0) {
            throw MovimientoException.conflicto("CUOTA_INCONSISTENTE", "Revisa el historial de la cuota.");
        }
        String estado = cuota.estadoAl(ahora.toLocalDate());
        if (estado.equals(cuota.estadoPersistido())) return;
        int filas = jdbc.update("""
            UPDATE aporte_programado c JOIN plan_ahorro p ON p.idplan = c.plan_ahorro_idplan
            JOIN meta_ahorro m ON m.idmeta_ahorro = p.meta_ahorro_idmeta_ahorro
            SET c.estado = ?, c.updated_at = CURRENT_TIMESTAMP
            WHERE c.idaporte_programado = ? AND m.usuario_idusuario = ?
            """, estado, cuotaId, usuario);
        if (filas != 1) throw new IllegalStateException("No se corrigió el cumplimiento de la cuota");
    }

}
