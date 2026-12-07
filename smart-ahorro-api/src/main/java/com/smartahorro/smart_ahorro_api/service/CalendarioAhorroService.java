package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** Calcula cuotas teóricas; no reserva dinero, no escribe ni evalúa viabilidad. */
@Service
public class CalendarioAhorroService {
    private static final BigDecimal MAX_MONTO = new BigDecimal("9999999999.99");
    public enum Frecuencia {
        semanal, quincenal, mensual;

        LocalDate vencimiento(LocalDate inicio, int periodo) {
            return switch (this) {
                case semanal -> inicio.plusWeeks(periodo);
                case quincenal -> inicio.plusDays(15L * periodo);
                case mensual -> inicio.plusMonths(periodo);
            };
        }
    }
    public record Cuota(LocalDate fecha, BigDecimal montoEsperado) {}
    public record Calendario(Frecuencia frecuencia, LocalDate inicio, LocalDate limite,
            int periodosDisponibles, BigDecimal montoPendiente, BigDecimal aporteRequerido,
            BigDecimal aporteEvaluado, List<Cuota> cuotas, BigDecimal totalProgramado,
            BigDecimal faltanteAlVencimiento, boolean cubreObjetivo) {
        public Calendario { cuotas = List.copyOf(cuotas); }
    }

    /** Si aporteElegido es null se calcula el aporte requerido, no una recomendación de capacidad.
     *  Las fechas siempre se derivan del día de inicio para conservar el anclaje mensual.
     *  El último vencimiento se recorta a la fecha límite si hay un período incompleto.
     */
    public Calendario calcular(BigDecimal pendiente, LocalDate inicio, LocalDate limite,
            Frecuencia frecuencia, BigDecimal aporteElegido) {
        pendiente = monetario(pendiente, false);
        validarFechas(inicio, limite, frecuencia);
        BigDecimal elegido = aporteElegido == null ? null : monetario(aporteElegido, true);
        if (pendiente.signum() == 0) {
            return new Calendario(frecuencia, inicio, limite, 0, pendiente, cero(),
                    elegido == null ? cero() : elegido, List.of(), cero(), cero(), true);
        }
        List<LocalDate> fechas = vencimientos(inicio, limite, frecuencia);
        BigDecimal requerido = pendiente.divide(BigDecimal.valueOf(fechas.size()), 2, RoundingMode.CEILING);
        BigDecimal evaluado = elegido == null ? requerido : elegido;
        BigDecimal restante = pendiente;
        List<Cuota> cuotas = new ArrayList<>();
        for (LocalDate fecha : fechas) {
            if (restante.signum() == 0) break;
            BigDecimal monto = evaluado.min(restante);
            cuotas.add(new Cuota(fecha, monto));
            restante = restante.subtract(monto);
        }
        return new Calendario(frecuencia, inicio, limite, fechas.size(), pendiente, requerido,
                evaluado, cuotas, pendiente.subtract(restante), restante, restante.signum() == 0);
    }

    /** Todos los vencimientos disponibles, incluso si el objetivo se cubre antes. */
    List<LocalDate> vencimientos(LocalDate inicio, LocalDate limite, Frecuencia frecuencia) {
        validarFechas(inicio, limite, frecuencia);
        List<LocalDate> fechas = new ArrayList<>();
        for (int periodo = 1; ; periodo++) {
            LocalDate fecha = frecuencia.vencimiento(inicio, periodo);
            if (!fecha.isBefore(limite)) {
                fechas.add(limite);
                break;
            }
            fechas.add(fecha);
        }
        return List.copyOf(fechas);
    }

    private static void validarFechas(LocalDate inicio, LocalDate limite, Frecuencia frecuencia) {
        if (inicio == null || limite == null || frecuencia == null || inicio.getYear() < 1000
                || limite.isBefore(inicio) || limite.isAfter(inicio.plusMonths(120))) {
            throw MovimientoException.invalido("Fechas o frecuencia de planificación inválidas.");
        }
    }

    private static BigDecimal cero() { return BigDecimal.ZERO.setScale(2); }

    private static BigDecimal monetario(BigDecimal monto, boolean positivo) {
        if (monto == null || monto.signum() < 0 || (positivo && monto.signum() == 0)
                || monto.compareTo(MAX_MONTO) > 0) {
            throw MovimientoException.invalido("Importe de planificación inválido.");
        }
        try {
            return monto.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw MovimientoException.invalido("El importe debe tener como máximo dos decimales.");
        }
    }
}
