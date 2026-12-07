package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse.Estado;
import com.smartahorro.smart_ahorro_api.dto.PatronesConsumoResponse;
import com.smartahorro.smart_ahorro_api.dto.RecomendacionesFinancierasResponse;
import com.smartahorro.smart_ahorro_api.dto.RecomendacionesFinancierasResponse.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Motor puro: no consulta datos, no cambia saldos, no persiste ni llama a proveedores externos. */
final class MotorRecomendacionesFinancieras {
    private MotorRecomendacionesFinancieras() {}

    static RecomendacionesFinancierasResponse generar(PatronesConsumoResponse patrones) {
        Objects.requireNonNull(patrones, "Los indicadores son obligatorios");
        var resumen = patrones.resumen();
        var contexto = resumen.contextoActual();
        var capacidad = contexto.capacidadAhorro();
        List<String> advertencias = new ArrayList<>();
        List<Recomendacion> resultado = new ArrayList<>();
        advertencias.add("Los indicadores representan movimientos registrados; pueden faltar operaciones reales.");
        advertencias.add("La capacidad estimada y el saldo disponible corresponden al contexto actual, no al cierre del período analizado.");
        if (resumen.incluyeDiaEnCurso()) {
            advertencias.add("El último día está en curso; los resultados tienen una hora de corte.");
        }
        if (resumen.movimientosSinHora() > 0) {
            advertencias.add("Hay movimientos históricos sin hora; su ubicación exacta dentro del día es desconocida.");
        }
        if (patrones.comparacion() == null || patrones.comparacion().estadoDatos() == EstadoDatos.SIN_MOVIMIENTOS) {
            advertencias.add("No hay registros suficientes del período anterior para interpretar una tendencia general.");
        } else if (patrones.comparacion().movimientosSinHora() > 0) {
            advertencias.add("El período anterior contiene movimientos sin hora; interpreta la comparación con cautela.");
        }
        if (capacidad.estado() == Estado.INCOMPLETA) {
            advertencias.add("La capacidad mensual estimada es desconocida por falta de datos del perfil.");
        }
        if (contexto.saldoDisponible() == null) {
            advertencias.add("No se conoce el saldo disponible actual; el balance registrado no lo sustituye.");
        }

        if (resumen.estadoDatos() != EstadoDatos.CON_MOVIMIENTOS) {
            advertencias.add("No hay registros de ambos tipos de movimiento en el período; no se puede concluir que exista excedente o déficit real.");
            resultado.add(recom(Codigo.COMPLETAR_REGISTROS, Prioridad.ALTA,
                    "Revisa los registros del período",
                    "Verifica que estén registrados todos los ingresos y gastos que realmente ocurrieron.",
                    "Faltan registros de uno o ambos tipos de movimiento. No se presupone que deban existir operaciones si no ocurrieron.", null,
                    cantidad("cantidadIngresos", resumen.cantidadIngresos(), "registros"),
                    cantidad("cantidadGastos", resumen.cantidadGastos(), "registros")));
        } else if (resumen.balance().signum() < 0) {
            resultado.add(recom(Codigo.REVISAR_DEFICIT_REGISTRADO, Prioridad.ALTA,
                    "Revisa el balance negativo registrado",
                    "Contrasta tus registros con el presupuesto y revisa qué gastos podrían ajustarse sin afectar necesidades esenciales.",
                    "Los gastos registrados superan los ingresos registrados del período. Esto no demuestra por sí solo falta de liquidez.", null,
                    cop("ingresos", resumen.ingresos()), cop("gastos", resumen.gastos()), cop("balance", resumen.balance())));
        } else if (resumen.balance().signum() == 0) {
            resultado.add(recom(Codigo.REVISAR_BALANCE_CERO, Prioridad.MEDIA,
                    "Revisa el margen de ahorro del período",
                    "Revisa el presupuesto y los compromisos antes de asumir nuevas obligaciones de ahorro.",
                    "Los ingresos y gastos registrados son iguales; no se observa excedente en este período.", null,
                    cop("ingresos", resumen.ingresos()), cop("gastos", resumen.gastos()), cop("balance", resumen.balance())));
        } else {
            resultado.add(recom(Codigo.EVALUAR_EXCEDENTE_REGISTRADO, Prioridad.INFORMATIVA,
                    "Evalúa el excedente registrado",
                    "Contrasta el resultado con tu saldo disponible y tus compromisos antes de decidir si puedes ahorrar.",
                    "Los ingresos registrados superan los gastos registrados. El excedente no equivale al saldo disponible ni garantiza capacidad futura.", null,
                    cop("ingresos", resumen.ingresos()), cop("gastos", resumen.gastos()), cop("balance", resumen.balance())));
        }

        // Con ningún movimiento solo se sugieren acciones para completar información, no ajustes financieros específicos.
        if (capacidad.estado() == Estado.INCOMPLETA) {
            resultado.add(recom(Codigo.COMPLETAR_PERFIL, Prioridad.MEDIA, "Completa tu perfil financiero",
                    "Verifica los ingresos, gastos y compromisos mensuales declarados.",
                    "Falta al menos un dato necesario para estimar la capacidad mensual. No se sustituye por cero.", null,
                    cantidad("perfilCompleto", 0, "indicador binario")));
        } else if (resumen.estadoDatos() != EstadoDatos.SIN_MOVIMIENTOS) {
            if (capacidad.estado() == Estado.NEGATIVA) {
                resultado.add(recom(Codigo.REVISAR_CAPACIDAD_NEGATIVA, Prioridad.ALTA,
                        "Revisa tus compromisos mensuales", "Revisa el presupuesto declarado antes de aumentar compromisos de ahorro.",
                        "Los gastos y compromisos declarados superan los ingresos estimados. Es una estimación mensual, no el balance registrado.", null,
                        cop("capacidadMensualEstimada", capacidad.capacidadMensual())));
            } else if (capacidad.estado() == Estado.CERO) {
                resultado.add(recom(Codigo.REVISAR_CAPACIDAD_CERO, Prioridad.MEDIA,
                        "Revisa la capacidad mensual estimada", "Comprueba si existe margen real antes de asumir un nuevo plan.",
                        "Los ingresos declarados equivalen a los gastos y compromisos declarados.", null,
                        cop("capacidadMensualEstimada", capacidad.capacidadMensual())));
            }
        }
        if (contexto.saldoDisponible() == null) {
            resultado.add(recom(Codigo.CONFIGURAR_SALDO, Prioridad.MEDIA, "Verifica el saldo disponible",
                    "Revisa la configuración del saldo inicial disponible.",
                    "El servicio de saldo no dispone de un monto calculable actualmente; no se interpreta como cero.", null,
                    cantidad("saldoCalculable", 0, "indicador binario")));
        } else if (resumen.estadoDatos() != EstadoDatos.SIN_MOVIMIENTOS && contexto.saldoDisponible().signum() < 0) {
            resultado.add(recom(Codigo.REVISAR_SALDO_NEGATIVO, Prioridad.ALTA, "Revisa el saldo disponible actual",
                    "Verifica los movimientos y ajustes registrados antes de asumir nuevos compromisos.",
                    "El saldo disponible calculado actualmente es negativo; no es el resultado del período seleccionado.", null,
                    cop("saldoDisponibleActual", contexto.saldoDisponible())));
        }

        if (resumen.cantidadGastos() > 0) {
            for (var oportunidad : patrones.oportunidades()) {
                var c = oportunidad.evidencia();
                switch (oportunidad.tipo()) {
                    case MAYOR_CONCENTRACION -> resultado.add(recom(Codigo.REVISAR_CONCENTRACION, Prioridad.MEDIA,
                            "Revisa la categoría de mayor gasto", "Revisa los registros de " + c.nombre() + " y sus posibles alternativas.",
                            "Es la categoría clasificada de mayor monto registrado. Una concentración alta no demuestra que el gasto sea innecesario.", c.categoriaId(),
                            cop("montoCategoria", c.total()), evidencia("porcentajeGastos", c.porcentajeGastos(), "%")));
                    case VARIABLE_REPETIDO -> resultado.add(recom(Codigo.REVISAR_VARIABLE_REPETIDO, Prioridad.MEDIA,
                            "Revisa los gastos variables repetidos", "Evalúa si puedes anticipar en el presupuesto los gastos variables de " + c.nombre() + ".",
                            "Se registraron gastos variables de esta categoría en varios días; su frecuencia no implica que sean prescindibles.", c.categoriaId(),
                            cop("gastosVariablesCategoria", c.variables()), cantidad("diasConGastosVariables", c.diasConGastosVariables(), "días")));
                    case AUMENTO_CATEGORIA -> resultado.add(recom(Codigo.REVISAR_AUMENTO_CATEGORIA, Prioridad.MEDIA,
                            "Revisa el aumento de gasto registrado", "Compara los registros de " + c.nombre() + " y revisa qué explica el cambio.",
                            "El monto registrado aumentó frente a la ventana anterior equivalente con base positiva. Puede haber diferencias de registro o necesidades.", c.categoriaId(),
                            cop("montoCategoria", c.total()), cop("montoCategoriaAnterior", c.totalAnterior()),
                            cop("variacionMontoCategoria", c.variacionMonto()), evidencia("variacionPorcentajeCategoria", c.variacionPorcentaje(), "%")));
                    case SIN_CLASIFICAR -> resultado.add(recom(Codigo.CLASIFICAR_GASTOS, Prioridad.INFORMATIVA,
                            "Mejora la clasificación de gastos", "Revisa si puedes asignar categorías apropiadas a los gastos sin clasificar.",
                            "Hay gastos registrados sin categoría, lo que limita la interpretación de la distribución.", null,
                            cop("gastosSinClasificar", c.total()), cantidad("cantidadSinClasificar", c.cantidad(), "registros")));
                }
            }
        }
        resultado.sort(Comparator.comparing(Recomendacion::prioridad));
        return new RecomendacionesFinancierasResponse(Fuente.REGLAS_INTERNAS, resumen.moneda(),
                resumen.inicio(), resumen.fin(), resumen.cortePeriodo(), advertencias, resultado);
    }

    private static Recomendacion recom(Codigo codigo, Prioridad prioridad, String titulo, String accion,
            String explicacion, Long categoriaId, Evidencia... evidencias) {
        return new Recomendacion(codigo, prioridad, titulo, accion, explicacion, categoriaId, List.of(evidencias));
    }
    private static Evidencia cop(String indicador, BigDecimal valor) { return evidencia(indicador, valor, "COP"); }
    private static Evidencia cantidad(String indicador, long valor, String unidad) {
        return evidencia(indicador, BigDecimal.valueOf(valor), unidad);
    }
    private static Evidencia evidencia(String indicador, BigDecimal valor, String unidad) {
        return new Evidencia(indicador, Objects.requireNonNull(valor), unidad);
    }
}
