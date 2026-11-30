
package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.repository.GastoRepository;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@Service
public class SemaforoFinancieroService {

    private final MetaAhorroRepository metaAhorroRepository;
    private final GastoRepository gastoRepository;

    public SemaforoFinancieroService(
            MetaAhorroRepository metaAhorroRepository,
            GastoRepository gastoRepository) {
        this.metaAhorroRepository = metaAhorroRepository;
        this.gastoRepository = gastoRepository;
    }

    public Map<String, Object> calcular(Long usuarioId) {

        BigDecimal ahorroAcumulado = metaAhorroRepository
                .findByUsuarioId(usuarioId)
                .stream()
                .map(meta -> meta.getMontoActual() != null
                        ? meta.getMontoActual()
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        LocalDate inicioMes = LocalDate.now().withDayOfMonth(1);

        BigDecimal gastoMensual = gastoRepository
                .findByUsuarioIdAndFechaGastoGreaterThanEqual(
                        usuarioId, inicioMes)
                .stream()
                .map(gasto -> gasto.getMonto() != null
                        ? gasto.getMonto()
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (gastoMensual.compareTo(BigDecimal.ZERO) <= 0) {

            Map<String, Object> resultado = new HashMap<>();
            resultado.put("color", "amarillo");
            resultado.put("meses_cubiertos", null);
            resultado.put(
                    "mensaje",
                    "Registra tus gastos para calcular tu semáforo."
            );

            return resultado;
        }

        BigDecimal mesesCubiertos = ahorroAcumulado.divide(
                gastoMensual, 1, RoundingMode.HALF_UP);

        String color;
        String mensaje;

        if (mesesCubiertos.compareTo(new BigDecimal("3.0")) >= 0) {
            color = "verde";
            mensaje = "Tu ahorro cubre 3 o más meses de tus gastos. ¡Vas muy bien!";
        } else if (mesesCubiertos.compareTo(BigDecimal.ONE) >= 0) {
            color = "amarillo";
            mensaje = "Tu ahorro cubre entre 1 y 3 meses de tus gastos. Sigue aportando.";
        } else {
            color = "rojo";
            mensaje = "Tu ahorro cubre menos de 1 mes de tus gastos. Es momento de priorizar el ahorro.";
        }

        Map<String, Object> resultado = new HashMap<>();
        resultado.put("color", color);
        resultado.put("meses_cubiertos", mesesCubiertos);
        resultado.put("mensaje", mensaje);

        return resultado;
    }
}
