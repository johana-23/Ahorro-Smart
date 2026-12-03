
package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.Gasto;
import com.smartahorro.smart_ahorro_api.entity.Ingreso;
import com.smartahorro.smart_ahorro_api.repository.GastoRepository;
import com.smartahorro.smart_ahorro_api.repository.IngresoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Service
public class SaldoDisponibleService {

    private final IngresoRepository ingresoRepository;
    private final GastoRepository gastoRepository;

    public SaldoDisponibleService(
            IngresoRepository ingresoRepository,
            GastoRepository gastoRepository) {
        this.ingresoRepository = ingresoRepository;
        this.gastoRepository = gastoRepository;
    }

    public record SaldoResultado(
            BigDecimal monto,
            LocalDateTime fechaReferencia) {
    }

    @Transactional(readOnly = true)
    public SaldoResultado calcular(
            Long usuarioId,
            LocalDateTime fechaReferencia) {

        BigDecimal saldo = calcularSaldoActual(usuarioId);

        return new SaldoResultado(
                saldo,
                fechaReferencia
        );
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularSaldoActual(Long usuarioId) {

        BigDecimal totalIngresos = ingresoRepository
                .findByUsuarioId(usuarioId)
                .stream()
                .map(Ingreso::getMonto)
                .filter(monto -> monto != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalGastos = gastoRepository
                .findByUsuarioId(usuarioId)
                .stream()
                .map(Gasto::getMonto)
                .filter(monto -> monto != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return totalIngresos
                .subtract(totalGastos)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
