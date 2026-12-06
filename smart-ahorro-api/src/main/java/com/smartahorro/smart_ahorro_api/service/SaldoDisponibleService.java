package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository;

@Service
public class SaldoDisponibleService {
    private final DashboardFinanzasRepository finanzas;
    public SaldoDisponibleService(DashboardFinanzasRepository finanzas) { this.finanzas = finanzas; }
    public record Resultado(BigDecimal monto, LocalDate fechaReferencia) {}
    @Transactional(readOnly = true)
    public Resultado calcular(long usuarioId, LocalDateTime ahora) {
        // MySQL conserva seis decimales; evitar redondear el límite hacia el futuro.
        ahora = ahora.truncatedTo(ChronoUnit.MICROS);
        LocalDate hoy = ahora.toLocalDate();
        var inicial = finanzas.saldoInicial(usuarioId).orElse(null);
        if (inicial == null || inicial.fecha().isAfter(hoy)) return new Resultado(null, inicial == null ? null : inicial.fecha());
        if (inicial.fechaHora() != null) {
            LocalDateTime corte = inicial.fechaHora();
            if (!corte.toLocalDate().equals(inicial.fecha()) || corte.isAfter(ahora)
                    || finanzas.hayMovimientosSinHoraEnCorte(usuarioId, inicial.fecha())) {
                // No ofrecer un saldo inventado si el corte es inconsistente o hay datos ambiguos.
                return new Resultado(null, inicial.fecha());
            }
            // El instante del corte está incluido en el saldo inicial. El repositorio de aportes
            // usa >=; avanzar un microsegundo equivale a > para DATETIME(6).
            return new Resultado(ReglasDashboard.saldo(inicial.monto(),
                    finanzas.ingresosPosteriores(usuarioId, corte, ahora),
                    finanzas.gastosPosteriores(usuarioId, corte, ahora),
                    finanzas.efectoAportes(usuarioId, corte.plusNanos(1000), ahora)), inicial.fecha());
        }
        // Compatibilidad histórica: no inventar una hora para los saldos anteriores.
        LocalDate desde = inicial.fecha().plusDays(1);
        if (desde.isAfter(hoy)) return new Resultado(inicial.monto(), inicial.fecha());
        return new Resultado(ReglasDashboard.saldo(inicial.monto(), finanzas.ingresosPosteriores(usuarioId, desde.atStartOfDay().minusNanos(1000), ahora),
                finanzas.gastosPosteriores(usuarioId, desde.atStartOfDay().minusNanos(1000), ahora), finanzas.efectoAportes(usuarioId, desde.atStartOfDay(), ahora)), inicial.fecha());
    }
}
