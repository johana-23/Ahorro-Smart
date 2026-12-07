package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService.Estado;
import com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService.Movimiento;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Reglas puras de reserva y transferencias. No realiza escrituras ni cambia el corte. */
public final class ReglasAportes {
    private ReglasAportes() {}
    private static final BigDecimal CERO = new BigDecimal("0.00");
    private static final BigDecimal MAXIMO = new BigDecimal("9999999999.99");

    public record Efectos(BigDecimal inicial, BigDecimal nuevosNetos) {
        public BigDecimal reserva() { return inicial.add(nuevosNetos); }
        public BigDecimal disponiblePotencial() { return nuevosNetos.negate(); }
    }

    public static BigDecimal montoPositivo(BigDecimal monto) {
        if (monto == null || monto.signum() <= 0 || monto.compareTo(MAXIMO) > 0) {
            throw MovimientoException.invalido("Monto de aporte inválido.");
        }
        try { return monto.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException ex) { throw MovimientoException.invalido("El aporte admite máximo dos decimales significativos."); }
    }

    /** Signos coherentes con DashboardFinanzasRepository.efectoAportes.
     * El efecto potencial todavía no considera el corte temporal. No autoriza por sí solo
     * una devolución, reversión o ajuste: los límites y referencias se validan al escribir.
     */
    public static Efectos efectos(String tipo, String tipoOrigen, BigDecimal monto) {
        var n = montoPositivo(monto);
        if (tipo == null) throw MovimientoException.invalido("Tipo de aporte inválido.");
        return switch (tipo) {
            case "saldo_inicial", "ajuste_inicial_aumento" -> new Efectos(n, CERO);
            case "ajuste_inicial_disminucion" -> new Efectos(n.negate(), CERO);
            case "normal", "compensacion_devolucion" -> new Efectos(CERO, n);
            case "devolucion" -> new Efectos(CERO, n.negate());
            case "reversion_aporte" -> {
                if ("normal".equals(tipoOrigen) || "compensacion_devolucion".equals(tipoOrigen)) {
                    yield new Efectos(CERO, n.negate());
                }
                if ("devolucion".equals(tipoOrigen)) yield new Efectos(CERO, n);
                throw MovimientoException.conflicto("ORIGEN_INVALIDO", "La reversión requiere un movimiento de transferencia válido de la misma meta.");
            }
            default -> throw MovimientoException.invalido("Tipo de aporte inválido.");
        };
    }

    /** Signos para totales de consulta. Los repositorios solo proporcionan el tipo de
     * origen cuando la referencia corresponde a un aporte de la misma meta.
     * No cambia las validaciones ni los efectos de las operaciones de escritura.
     */
    public static Efectos efectosParaReporte(String tipo, String tipoOrigen) {
        if ("compensacion_devolucion".equals(tipo) && !"devolucion".equals(tipoOrigen)) {
            throw MovimientoException.conflicto("ORIGEN_INVALIDO",
                    "La compensación requiere una devolución de la misma meta.");
        }
        return efectos(tipo, tipoOrigen, BigDecimal.ONE);
    }

    /** Reutiliza la clasificación temporal de movimientos existentes. Null significa
     * corte inconsistente; cero significa que no afecta al disponible en ese instante.
     */
    public static BigDecimal efectoDisponible(Estado estado, Efectos efectos, LocalDateTime fecha) {
        var potencial = efectos.disponiblePotencial();
        if (potencial.signum() == 0) return CERO;
        if (fecha == null) throw MovimientoException.invalido("Fecha de aporte inválida.");
        return MovimientoFinancieroService.efecto(estado, new Movimiento(potencial.abs(),
                fecha.toLocalDate(), fecha.toLocalTime(), potencial.signum() < 0));
    }

    public record ResultadoNuevo(BigDecimal reservaPosterior, BigDecimal disponiblePosterior) {}

    /** Validación de un aporte real nuevo fechado por el servidor, antes de persistir.
     * A diferencia de un gasto histórico, el aporte nuevo debe transferir dinero efectivamente.
     */
    public static ResultadoNuevo validarNuevo(MetaAhorro meta, Estado estado, BigDecimal monto) {
        var n = montoPositivo(monto);
        if (!"en_progreso".equals(meta.getEstadoMeta())) {
            throw MovimientoException.conflicto("META_NO_ACTIVA", "Solo se admiten nuevos aportes a metas en progreso.");
        }
        var actual = meta.getMontoActual();
        var objetivo = meta.getMontoObjetivo();
        if (actual == null || objetivo == null || actual.signum() < 0 || objetivo.signum() <= 0) {
            throw MovimientoException.conflicto("RESERVA_INCONSISTENTE", "Revisa el ahorro reservado de la meta.");
        }
        if (n.compareTo(objetivo.subtract(actual)) > 0) {
            throw MovimientoException.conflicto("APORTE_SUPERA_OBJETIVO", "El aporte supera el monto pendiente de la meta.");
        }
        if (estado.inicial() == null) {
            throw MovimientoException.conflicto("SALDO_NO_CONFIGURADO", "Configura el saldo inicial antes de aportar.");
        }
        var efecto = efectoDisponible(estado, efectos("normal", null, n), estado.ahora());
        if (efecto == null || estado.saldo() == null) {
            throw MovimientoException.conflicto("SALDO_NO_CALCULABLE", "Aclara el saldo disponible antes de aportar.");
        }
        if (efecto.compareTo(n.negate()) != 0) {
            throw MovimientoException.conflicto("APORTE_FUERA_CORTE", "El aporte debe afectar al disponible después de su corte financiero.");
        }
        var posterior = estado.saldo().add(efecto);
        if (posterior.signum() < 0) {
            throw MovimientoException.conflicto("SALDO_INSUFICIENTE", "El aporte supera el saldo disponible.");
        }
        return new ResultadoNuevo(actual.add(n), posterior);
    }
}
