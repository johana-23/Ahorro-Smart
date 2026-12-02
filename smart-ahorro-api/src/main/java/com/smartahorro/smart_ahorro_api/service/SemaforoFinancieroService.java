
package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository;

@Service
public class SemaforoFinancieroService {
    private final DashboardFinanzasRepository finanzas;
    public SemaforoFinancieroService(DashboardFinanzasRepository finanzas) { this.finanzas = finanzas; }
    public Map<String,Object> calcular(Long usuarioId) {
        return calcular(usuarioId, LocalDate.now(java.time.ZoneId.of("America/Bogota")), finanzas.reserva(usuarioId));
    }
    public Map<String,Object> calcular(Long usuarioId, LocalDate hoy, BigDecimal reserva) {
        // Criterio provisional explícito: tres meses calendario completos; no mezclar el mes parcial.
        LocalDate fin = hoy.withDayOfMonth(1).minusDays(1);
        LocalDate inicio = hoy.withDayOfMonth(1).minusMonths(3);
        BigDecimal total = finanzas.gastos(usuarioId, inicio, fin);
        // No equiparar meses sin registros con meses de gasto cero.
        int meses = 0;
        for (int i=0; i<3; i++) {
            LocalDate mes = inicio.plusMonths(i);
            if (finanzas.gastos(usuarioId, mes, mes.plusMonths(1).minusDays(1)).signum() > 0) meses++;
        }
        String color = ReglasDashboard.color(reserva, total, meses == 3 ? 3 : 0);
        String mensaje = switch (color) {
            case "verde" -> "Tu ahorro reservado cubre al menos tres meses de gastos.";
            case "amarillo" -> "Tu ahorro reservado cubre entre uno y menos de tres meses de gastos.";
            case "rojo" -> "Tu ahorro reservado cubre menos de un mes de gastos.";
            default -> "Información insuficiente: registra gastos en los tres meses completos de referencia.";
        };
        Map<String,Object> resultado = new HashMap<>();
        resultado.put("color", color); resultado.put("mensaje", mensaje);
        resultado.put("meses_cubiertos", meses == 3 && total.signum()>0 ? reserva.multiply(BigDecimal.valueOf(3)).divide(total, 2, RoundingMode.HALF_UP) : null);
        resultado.put("inicio", inicio.toString()); resultado.put("fin", fin.toString());
        return resultado;
    }
}
