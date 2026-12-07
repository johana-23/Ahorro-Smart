package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.smartahorro.smart_ahorro_api.dto.DashboardResponse.SemaforoDTO;
import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository;

@Service
public class SemaforoFinancieroService {
    private static final int MESES_REFERENCIA = 3;
    private static final BigDecimal TRES = BigDecimal.valueOf(MESES_REFERENCIA);
    private final DashboardFinanzasRepository finanzas;

    public SemaforoFinancieroService(DashboardFinanzasRepository finanzas) {
        this.finanzas = finanzas;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SemaforoDTO calcular(Long usuarioId) {
        return calcular(usuarioId, MovimientoFinancieroService.ahora().toLocalDate(), finanzas.reserva(usuarioId));
    }

    /** La reserva y la fecha proceden del mismo corte de lectura del dashboard. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SemaforoDTO calcular(Long usuarioId, LocalDate hoy, BigDecimal reserva) {
        LocalDate inicio = hoy.withDayOfMonth(1).minusMonths(MESES_REFERENCIA);
        LocalDate fin = hoy.withDayOfMonth(1).minusDays(1);
        BigDecimal total = BigDecimal.ZERO;
        int mesesConGastos = 0;
        List<SemaforoDTO.MesReferencia> detalle = new ArrayList<>();
        // Una consulta por mes completo. La misma suma respalda el color y sus datos explicativos.
        for (int i = 0; i < MESES_REFERENCIA; i++) {
            LocalDate mes = inicio.plusMonths(i);
            LocalDate ultimoDia = mes.plusMonths(1).minusDays(1);
            BigDecimal gastos = finanzas.gastos(usuarioId, mes, ultimoDia);
            total = total.add(gastos);
            if (gastos.signum() > 0) mesesConGastos++;
            detalle.add(new SemaforoDTO.MesReferencia(mes.toString(), ultimoDia.toString(), gastos));
        }
        boolean suficiente = mesesConGastos == MESES_REFERENCIA && total.signum() > 0;
        String color = ReglasDashboard.color(reserva, total, suficiente ? MESES_REFERENCIA : 0);
        SemaforoDTO resultado = new SemaforoDTO();
        resultado.setColor(color);
        resultado.setMensaje(switch (color) {
            case "verde" -> "Tu ahorro reservado cubre al menos tres meses de gastos.";
            case "amarillo" -> "Tu ahorro reservado cubre entre uno y menos de tres meses de gastos.";
            case "rojo" -> "Tu ahorro reservado cubre menos de un mes de gastos.";
            default -> suficiente ? "No se dispone de la reserva necesaria para calcular la cobertura."
                    : "Información insuficiente: registra gastos en los tres meses completos de referencia.";
        });
        resultado.setInicio(inicio.toString());
        resultado.setFin(fin.toString());
        resultado.setReserva(reserva);
        resultado.setGastoTotalReferencia(total);
        resultado.setMesesConGastos(mesesConGastos);
        resultado.setMesesReferencia(List.copyOf(detalle));
        // El promedio se presenta en COP con centavos. No se usa redondeado para clasificar.
        resultado.setGastoMensualPromedio(suficiente ? total.divide(TRES, 2, RoundingMode.HALF_UP) : null);
        // Truncar la cobertura evita mostrar 1 o 3 meses antes de alcanzar dichos umbrales.
        resultado.setMesesCubiertos(suficiente && reserva != null
                ? reserva.multiply(TRES).divide(total, 4, RoundingMode.FLOOR) : null);
        return resultado;
    }
}
