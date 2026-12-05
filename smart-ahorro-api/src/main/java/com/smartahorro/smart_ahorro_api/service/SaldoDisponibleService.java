package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class SaldoDisponibleService {
    private final DashboardFinanzasRepository finanzas;
    public SaldoDisponibleService(DashboardFinanzasRepository finanzas) { this.finanzas = finanzas; }
    public record Resultado(BigDecimal monto, LocalDate fechaReferencia) {}
    @Transactional(readOnly = true)
    public Resultado calcular(long usuarioId, LocalDateTime ahora) {
        LocalDate hoy = ahora.toLocalDate();
        var inicial = finanzas.saldoInicial(usuarioId).orElse(null);
        if (inicial == null || inicial.fecha().isAfter(hoy)) return new Resultado(null, inicial == null ? null : inicial.fecha());
        // RN-006: posteriores a la fecha de corte. DATE no distingue horas del día de referencia.
        LocalDate desde = inicial.fecha().plusDays(1);
        if (desde.isAfter(hoy)) return new Resultado(inicial.monto(), inicial.fecha());
        return new Resultado(ReglasDashboard.saldo(inicial.monto(), finanzas.ingresos(usuarioId, desde, hoy),
                finanzas.gastos(usuarioId, desde, hoy), finanzas.efectoAportes(usuarioId, desde.atStartOfDay(), ahora)), inicial.fecha());
    }
}
