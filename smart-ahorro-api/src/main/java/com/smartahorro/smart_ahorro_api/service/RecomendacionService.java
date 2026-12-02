
package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.stereotype.Service;

@Service
public class RecomendacionService {

    private final AnalisisFinancieroService analisisFinancieroService;

    public RecomendacionService(
            AnalisisFinancieroService analisisFinancieroService) {
        this.analisisFinancieroService = analisisFinancieroService;
    }

    public String generar(Long usuarioId) {

        return generar(analisisFinancieroService.generar(usuarioId));
    }

    public String generar(Map<String,Object> analisis) {

        BigDecimal gastosMes = obtenerDecimal(analisis, "gastos_mes");
        BigDecimal porcentajeVariable =
                obtenerDecimal(analisis, "porcentaje_variable");
        BigDecimal categoriaTopMonto =
                obtenerDecimal(analisis, "categoria_top_monto");
        BigDecimal balanceMes =
                obtenerDecimal(analisis, "balance_mes");

        String categoriaTop =
                (String) analisis.get("categoria_top");

        if (gastosMes.compareTo(BigDecimal.ZERO) == 0) {
            return "Aún no tienes gastos registrados este mes. "
                    + "¡Empieza a registrar para recibir recomendaciones personalizadas!";
        }

        if (porcentajeVariable.compareTo(new BigDecimal("40")) > 0) {
            return "El " + porcentajeVariable.toPlainString()
                    + "% de tu gasto de este mes es variable. "
                    + "Intenta anticipar esos gastos en tu presupuesto.";
        }

        if (categoriaTop != null
                && categoriaTopMonto != null
                && categoriaTopMonto.compareTo(
                        gastosMes.multiply(new BigDecimal("0.4"))) > 0) {

            return "La categoría \"" + categoriaTop
                    + "\" concentra más del 40% de tu gasto este mes. "
                    + "Revisa si puedes reducirla.";
        }

        if (balanceMes.compareTo(BigDecimal.ZERO) < 0) {
            return "Tus gastos superaron tus ingresos este mes. "
                    + "Prioriza reducir gastos variables antes que aumentar el ahorro.";
        }

        if (balanceMes.signum() == 0) return "No se registra excedente en el período. Revisa tus ingresos y gastos.";
        return "Considera destinar parte del excedente registrado este mes "
                + "a una de tus metas de ahorro activas.";
    }

    private BigDecimal obtenerDecimal(
            Map<String, Object> datos, String clave) {

        Object valor = datos.get(clave);

        if (valor instanceof BigDecimal) {
            return (BigDecimal) valor;
        }

        if (valor instanceof Number) {
            return new BigDecimal(valor.toString());
        }

        return BigDecimal.ZERO;
    }
}
