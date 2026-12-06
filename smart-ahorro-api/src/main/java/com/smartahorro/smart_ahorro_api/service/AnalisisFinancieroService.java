package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.smartahorro.smart_ahorro_api.entity.Categoria;
import com.smartahorro.smart_ahorro_api.entity.Gasto;
import com.smartahorro.smart_ahorro_api.repository.CategoriaRepository;
import com.smartahorro.smart_ahorro_api.repository.GastoRepository;
import com.smartahorro.smart_ahorro_api.repository.IngresoRepository;

@Service
public class AnalisisFinancieroService {

    private final IngresoRepository ingresoRepository;
    private final GastoRepository gastoRepository;
    private final CategoriaRepository categoriaRepository;

    public AnalisisFinancieroService(
            IngresoRepository ingresoRepository,
            GastoRepository gastoRepository,
            CategoriaRepository categoriaRepository) {
        this.ingresoRepository = ingresoRepository;
        this.gastoRepository = gastoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    public Map<String, Object> generar(Long usuarioId) {

        return generar(usuarioId, MovimientoFinancieroService.ahora());
    }

    public Map<String, Object> generar(Long usuarioId, LocalDate hoy) {
        LocalDateTime ahora=MovimientoFinancieroService.ahora();
        return generar(usuarioId, hoy.equals(ahora.toLocalDate()) ? ahora : hoy.atTime(LocalTime.MAX));
    }

    public Map<String,Object> generar(Long usuarioId, LocalDateTime ahora) {
        LocalDate hoy=ahora.toLocalDate();
        LocalDate inicioMes = hoy.withDayOfMonth(1);

        // ==========================
        // INGRESOS DEL MES
        // ==========================

        BigDecimal ingresosMes = ingresoRepository
                .findByUsuarioIdAndFechaIngresoBetween(
                        usuarioId, inicioMes, hoy)
                .stream()
                .filter(i -> efectivo(i.getFechaIngreso(),i.getHoraIngreso(),ahora))
                .map(i -> i.getMonto() != null
                        ? i.getMonto()
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // ==========================
        // GASTOS DEL MES
        // ==========================

        List<Gasto> gastos = gastoRepository
                .findByUsuarioIdAndFechaGastoBetween(
                        usuarioId, inicioMes, hoy).stream().filter(g->efectivo(g.getFechaGasto(),g.getHoraGasto(),ahora)).toList();

        BigDecimal gastosMes = sumar(gastos);

        // ==========================
        // GASTOS FIJOS Y VARIABLES
        // ==========================

        BigDecimal gastoFijo = sumarPorTipo(gastos, "fijo");

        BigDecimal gastoVariable = sumarPorTipo(gastos, "variable");

        // ==========================
        // BALANCE
        // ==========================

        BigDecimal balanceMes = ingresosMes.subtract(gastosMes);

        // ==========================
        // PORCENTAJE VARIABLE
        // ==========================

        BigDecimal porcentajeVariable = BigDecimal.ZERO;

        if (gastosMes.compareTo(BigDecimal.ZERO) > 0) {

            porcentajeVariable = gastoVariable
                    .multiply(new BigDecimal("100"))
                    .divide(
                            gastosMes,
                            1,
                            RoundingMode.HALF_UP
                    );
        }

        // ==========================
        // CATEGORÍA CON MAYOR GASTO
        // ==========================

        String categoriaTop = null;
        BigDecimal categoriaTopMonto = null;

        // Agrupar el mismo conjunto de gastos ya filtrado por instante efectivo.
        Map<Long,BigDecimal> porCategoria=new HashMap<>();
        for(Gasto g:gastos) porCategoria.merge(g.getCategoriaId(),g.getMonto(),BigDecimal::add);
        var top=porCategoria.entrySet().stream().sorted(
                Map.Entry.<Long,BigDecimal>comparingByValue().reversed()
                .thenComparing(Map.Entry::getKey,java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .findFirst().orElse(null);
        if(top!=null) {
            categoriaTopMonto=top.getValue();
            categoriaTop=top.getKey()==null?"Sin clasificar":categoriaRepository.findById(top.getKey()).map(Categoria::getNombreCategoria).orElse("Sin clasificar");
        }

        // ==========================
        // RESULTADO
        // ==========================

        Map<String, Object> resultado = new HashMap<>();

        resultado.put("inicio", inicioMes.toString());
        resultado.put("fin", hoy.toString());
        resultado.put("ingresos_mes", ingresosMes);
        resultado.put("gastos_mes", gastosMes);
        resultado.put("balance_mes", balanceMes);
        resultado.put("gasto_fijo", gastoFijo);
        resultado.put("gasto_variable", gastoVariable);
        resultado.put("porcentaje_variable", porcentajeVariable);
        resultado.put("categoria_top", categoriaTop);
        resultado.put("categoria_top_monto", categoriaTopMonto);

        return resultado;
    }

    private boolean efectivo(LocalDate fecha, LocalTime hora, LocalDateTime ahora) {
        return hora==null || !fecha.atTime(hora).isAfter(ahora);
    }

    /**
     * Suma los montos de una lista de gastos.
     */
    private BigDecimal sumar(List<Gasto> gastos) {

        return gastos.stream()
                .map(g -> g.getMonto() != null
                        ? g.getMonto()
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Suma los gastos según su tipo:
     * fijo o variable.
     */
    private BigDecimal sumarPorTipo(
            List<Gasto> gastos,
            String tipo) {

        return gastos.stream()
                .filter(g -> tipo.equalsIgnoreCase(
                        g.getTipoGasto()))
                .map(g -> g.getMonto() != null
                        ? g.getMonto()
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}