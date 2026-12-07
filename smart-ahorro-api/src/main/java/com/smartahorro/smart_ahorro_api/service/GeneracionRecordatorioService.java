package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.repository.PreferenciaRecordatorioRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GeneracionRecordatorioService {
    private final PreferenciaRecordatorioRepository preferencias;
    private final NotificacionService avisos;
    private final MovimientoFinancieroService finanzas;

    public GeneracionRecordatorioService(PreferenciaRecordatorioRepository preferencias,
            NotificacionService avisos, MovimientoFinancieroService finanzas) {
        this.preferencias = preferencias;
        this.avisos = avisos;
        this.finanzas = finanzas;
    }

    record Periodo(LocalDate inicio, LocalDateTime programado) {
        boolean pendiente(LocalDateTime ultima) {
            return ultima == null || ultima.isBefore(inicio.atStartOfDay());
        }
    }

    /** Último instante programado que ya venció. No recorre ni acumula períodos anteriores.
     * Las fechas y horas son locales de Colombia, sin conversiones de TIME de MySQL. */
    static Periodo ultimoVencimiento(String frecuencia, LocalTime hora, LocalDateTime ahora) {
        LocalDate hoy = ahora.toLocalDate();
        LocalDate inicio = switch (frecuencia) {
            case "diaria" -> hoy;
            case "semanal" -> hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case "mensual" -> hoy.withDayOfMonth(1);
            default -> throw new IllegalArgumentException("Frecuencia de recordatorio inválida.");
        };
        if (inicio.atTime(hora).isAfter(ahora)) {
            inicio = switch (frecuencia) {
                case "diaria" -> inicio.minusDays(1);
                case "semanal" -> inicio.minusWeeks(1);
                case "mensual" -> inicio.minusMonths(1);
                default -> throw new IllegalArgumentException("Frecuencia de recordatorio inválida.");
            };
        }
        return new Periodo(inicio, inicio.atTime(hora));
    }

    /** Una transacción por usuario. El aviso y su marca de generación se confirman juntos.
     * El bloqueo comparte el protocolo de T01/T03 y protege ante varios procesos. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean generar(long usuario) {
        finanzas.bloquear(usuario);
        var p = preferencias.consultar(usuario).orElse(null);
        if (p == null || !p.habilitado()) return false;
        LocalDateTime ahora = MovimientoFinancieroService.ahora().truncatedTo(ChronoUnit.SECONDS);
        var periodo = ultimoVencimiento(p.frecuencia(), p.horaPreferida(), ahora);
        // Conservar la última generación al cambiar hora/frecuencia evita avisos repetidos
        // dentro del período aplicable, incluso tras reactivar la preferencia.
        if (!periodo.pendiente(p.fechaUltimaGeneracion())) return false;
        String clave = "recordatorio:" + p.frecuencia() + ":" + periodo.inicio();
        avisos.registrarEvento(usuario, "recordatorio",
                "Revisa tus ingresos, gastos y metas de ahorro para seguir avanzando en tu planificación financiera.",
                clave);
        preferencias.registrarGeneracion(usuario, ahora);
        return true;
    }
}
