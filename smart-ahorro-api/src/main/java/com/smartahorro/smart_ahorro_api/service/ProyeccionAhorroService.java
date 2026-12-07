package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.ProyeccionMetaResponse;
import com.smartahorro.smart_ahorro_api.dto.ProyeccionMetaResponse.Estado;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;

/** Proyección pura a partir de una reserva actual y una planificación hipotética.
 * No consulta ni modifica saldos, planes, metas o aportes persistidos. */
@Service
public class ProyeccionAhorroService {
    private static final BigDecimal CERO = new BigDecimal("0.00");
    private static final BigDecimal MAX_MONTO = new BigDecimal("9999999999.99");
    private static final List<String> SUPUESTOS = List.of(
            "Se parte de la reserva actual y se supone un aporte por vencimiento del calendario hipotético, sin intereses ni retiros.",
            "Se conserva el importe y la frecuencia elegidos; el último aporte se limita al pendiente.",
            "El último vencimiento dentro del plazo se recorta a la fecha límite si corresponde. Si queda un faltante, se supone una continuación de la misma frecuencia desde esa fecha, o desde hoy si el plazo ya venció.",
            "La fecha es estimada y no garantiza fondos suficientes. No es una reconstrucción histórica ni el calendario de un plan persistido.");
    private final CalendarioAhorroService calendarios;

    public ProyeccionAhorroService(CalendarioAhorroService calendarios) {
        this.calendarios = calendarios;
    }

    public ProyeccionMetaResponse proyectar(BigDecimal objetivo, BigDecimal reserva,
            LocalDate base, LocalDate limite, Frecuencia frecuencia, BigDecimal aportePeriodico) {
        objetivo = monetario(objetivo, true);
        reserva = monetario(reserva, false);
        BigDecimal aporte = aportePeriodico == null ? null : monetario(aportePeriodico, false);
        if (base == null || limite == null || base.getYear() < 1000 || base.getYear() > 9999
                || limite.getYear() < 1000 || limite.getYear() > 9999 || limite.isAfter(base.plusMonths(120))) {
            throw MovimientoException.invalido("Fechas de proyección inválidas.");
        }
        if (aporte != null && aporte.signum() > 0 && frecuencia == null) {
            throw MovimientoException.invalido("Indica la frecuencia del aporte periódico.");
        }
        BigDecimal pendiente = objetivo.subtract(reserva).max(CERO);
        boolean vencido = limite.isBefore(base);
        // En un plazo pasado no inferir la reserva que existía al vencimiento.
        BigDecimal programado = vencido ? null : CERO;
        BigDecimal faltante = vencido ? null : pendiente;
        Boolean cubre = vencido ? null : pendiente.signum() == 0;
        Long necesarios = null;
        LocalDate estimada = null;
        Estado estado;
        if (pendiente.signum() == 0) {
            necesarios = 0L;
            estimada = base; // cero tiempo adicional; no es fecha histórica de cumplimiento
            estado = Estado.OBJETIVO_CUBIERTO;
        } else if (aporte == null || aporte.signum() == 0) {
            estado = Estado.SIN_APORTE;
        } else {
            necesarios = cantidad(pendiente, aporte);
            LocalDate ancla = base;
            BigDecimal restante = pendiente;
            if (!vencido) {
                var calendario = calendarios.calcular(pendiente, base, limite, frecuencia, aporte);
                programado = calendario.totalProgramado();
                faltante = calendario.faltanteAlVencimiento();
                cubre = calendario.cubreObjetivo();
                restante = faltante;
                if (calendario.cubreObjetivo()) {
                    estimada = calendario.cuotas().getLast().fecha();
                } else {
                    ancla = limite;
                }
            }
            if (estimada == null) {
                estimada = fechaFutura(ancla, frecuencia, cantidad(restante, aporte));
            }
            estado = estimada == null ? Estado.FECHA_FUERA_RANGO
                    : estimada.isAfter(limite) ? Estado.FUERA_DE_PLAZO : Estado.EN_PLAZO;
        }
        Long dias = estimada == null ? null : ChronoUnit.DAYS.between(base, estimada);
        return new ProyeccionMetaResponse(base, limite, objetivo, reserva, pendiente, frecuencia,
                aporte, necesarios, estimada, dias, programado, faltante, cubre, estado, SUPUESTOS);
    }

    private static long cantidad(BigDecimal pendiente, BigDecimal aporte) {
        return pendiente.divide(aporte, 0, RoundingMode.CEILING).longValueExact();
    }

    /** El número de aportes puede ser muy grande. No materializar cuotas después del plazo
     * ni devolver fechas fuera del rango utilizable por la aplicación (años 1000–9999). */
    private static LocalDate fechaFutura(LocalDate ancla, Frecuencia frecuencia, long cantidad) {
        if (cantidad > Integer.MAX_VALUE) return null;
        try {
            var fecha = frecuencia.vencimiento(ancla, Math.toIntExact(cantidad));
            return fecha.getYear() > 9999 ? null : fecha;
        } catch (DateTimeException | ArithmeticException ex) {
            return null;
        }
    }

    private static BigDecimal monetario(BigDecimal valor, boolean positivo) {
        if (valor == null || valor.signum() < 0 || (positivo && valor.signum() == 0)
                || valor.compareTo(MAX_MONTO) > 0) {
            throw MovimientoException.invalido("Importe de proyección inválido.");
        }
        try { return valor.setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException ex) {
            throw MovimientoException.invalido("Los importes admiten máximo dos decimales.");
        }
    }
}
