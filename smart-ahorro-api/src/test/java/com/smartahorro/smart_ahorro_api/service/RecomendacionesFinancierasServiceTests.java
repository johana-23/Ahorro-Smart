package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse;
import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse;
import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse.Estado;
import com.smartahorro.smart_ahorro_api.dto.PatronesConsumoResponse;
import com.smartahorro.smart_ahorro_api.dto.PatronesConsumoResponse.*;
import com.smartahorro.smart_ahorro_api.dto.RecomendacionesFinancierasResponse;
import com.smartahorro.smart_ahorro_api.dto.RecomendacionesFinancierasResponse.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecomendacionesFinancierasServiceTests {
    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);
    private static final LocalDateTime CORTE = LocalDateTime.of(2026, 12, 6, 12, 0);
    private static BigDecimal monto(String valor) { return valor == null ? null : new BigDecimal(valor); }

    private PatronesConsumoResponse patrones(String ingresos, String gastos, EstadoDatos estado,
            Estado estadoCapacidad, String capacidad, String saldo, List<Oportunidad> oportunidades) {
        var i = monto(ingresos);
        var g = monto(gastos);
        long ni = estado == EstadoDatos.SOLO_GASTOS || estado == EstadoDatos.SIN_MOVIMIENTOS ? 0 : 2;
        long ng = estado == EstadoDatos.SOLO_INGRESOS || estado == EstadoDatos.SIN_MOVIMIENTOS ? 0 : 3;
        var contexto = new AnalisisFinancieroResponse.ContextoActual(CORTE,
                new CapacidadAhorroResponse(monto(capacidad), estadoCapacidad), monto(saldo),
                saldo == null ? null : INICIO);
        var resumen = new AnalisisFinancieroResponse(1L, "COP", "America/Bogota", INICIO,
                CORTE.toLocalDate(), CORTE, true, i, g, i.subtract(g), ni, ng,
                BigDecimal.ZERO, g, g.signum() == 0 ? null : monto("100.0"), BigDecimal.ZERO,
                0, 0, estado, contexto);
        return new PatronesConsumoResponse(resumen, 6, oportunidades.stream().map(Oportunidad::evidencia).distinct().toList(), null, oportunidades);
    }

    private List<Codigo> codigos(RecomendacionesFinancierasResponse respuesta) {
        return respuesta.recomendaciones().stream().map(Recomendacion::codigo).toList();
    }

    @Test void ausenciaDeDatosNoInventaExcedenteNiCapacidad() {
        var respuesta = MotorRecomendacionesFinancieras.generar(patrones("0", "0", EstadoDatos.SIN_MOVIMIENTOS,
                Estado.INCOMPLETA, null, null, List.of()));
        assertEquals(List.of(Codigo.COMPLETAR_REGISTROS, Codigo.COMPLETAR_PERFIL, Codigo.CONFIGURAR_SALDO), codigos(respuesta));
        assertEquals(Fuente.REGLAS_INTERNAS, respuesta.fuente());
        assertTrue(respuesta.advertencias().stream().anyMatch(a -> a.contains("desconocida")));
        assertTrue(respuesta.recomendaciones().stream().allMatch(r -> !r.evidencias().isEmpty()));
    }

    @Test void soloUnTipoDeMovimientoNoPruebaDeficitNiExcedente() {
        for (var estado : List.of(EstadoDatos.SOLO_INGRESOS, EstadoDatos.SOLO_GASTOS)) {
            var respuesta = MotorRecomendacionesFinancieras.generar(patrones(
                    estado == EstadoDatos.SOLO_INGRESOS ? "100" : "0",
                    estado == EstadoDatos.SOLO_GASTOS ? "100" : "0", estado,
                    Estado.POSITIVA, "20", "100", List.of()));
            assertEquals(List.of(Codigo.COMPLETAR_REGISTROS), codigos(respuesta));
        }
    }

    @Test void deficitRegistradoYCapacidadNegativaSonIndicadoresDistintos() {
        var respuesta = MotorRecomendacionesFinancieras.generar(patrones("100", "130", EstadoDatos.CON_MOVIMIENTOS,
                Estado.NEGATIVA, "-50", "-10", List.of()));
        assertEquals(List.of(Codigo.REVISAR_DEFICIT_REGISTRADO, Codigo.REVISAR_CAPACIDAD_NEGATIVA,
                Codigo.REVISAR_SALDO_NEGATIVO), codigos(respuesta));
        assertEquals(monto("-30"), respuesta.recomendaciones().getFirst().evidencias().getLast().valor());
        assertEquals(monto("-50"), respuesta.recomendaciones().get(1).evidencias().getFirst().valor());
        assertTrue(respuesta.recomendaciones().stream().allMatch(r -> r.prioridad() == Prioridad.ALTA));
    }

    @Test void ceroEsConocidoYNoEquivaleADatosFaltantes() {
        var respuesta = MotorRecomendacionesFinancieras.generar(patrones("100", "100", EstadoDatos.CON_MOVIMIENTOS,
                Estado.CERO, "0", "0", List.of()));
        assertEquals(List.of(Codigo.REVISAR_BALANCE_CERO, Codigo.REVISAR_CAPACIDAD_CERO), codigos(respuesta));
    }

    @Test void excedenteRegistradoNoPrometeDineroDisponible() {
        var respuesta = MotorRecomendacionesFinancieras.generar(patrones("150", "100", EstadoDatos.CON_MOVIMIENTOS,
                Estado.INCOMPLETA, null, null, List.of()));
        assertEquals(List.of(Codigo.COMPLETAR_PERFIL, Codigo.CONFIGURAR_SALDO, Codigo.EVALUAR_EXCEDENTE_REGISTRADO), codigos(respuesta));
        assertTrue(respuesta.recomendaciones().getLast().explicacion().contains("no equivale al saldo disponible"));
    }

    @Test void oportunidadesConservanEvidenciaYOrdenDeterminista() {
        var c = new Categoria(5L, "Alimentación", monto("80"), 3, monto("0"), monto("80"), 3, 3,
                monto("26.67"), monto("80"), monto("50"), monto("30"), monto("60"));
        var sin = new Categoria(null, "Sin clasificar", monto("20"), 1, monto("0"), monto("20"), 1, 1,
                monto("20"), monto("20"), monto("0"), monto("20"), null);
        var datos = patrones("200", "100", EstadoDatos.CON_MOVIMIENTOS, Estado.POSITIVA, "50", "100",
                List.of(new Oportunidad(TipoOportunidad.MAYOR_CONCENTRACION, c),
                        new Oportunidad(TipoOportunidad.VARIABLE_REPETIDO, c),
                        new Oportunidad(TipoOportunidad.AUMENTO_CATEGORIA, c),
                        new Oportunidad(TipoOportunidad.SIN_CLASIFICAR, sin)));
        var respuesta = MotorRecomendacionesFinancieras.generar(datos);
        assertEquals(respuesta, MotorRecomendacionesFinancieras.generar(datos));
        assertEquals(List.of(Codigo.REVISAR_CONCENTRACION, Codigo.REVISAR_VARIABLE_REPETIDO,
                Codigo.REVISAR_AUMENTO_CATEGORIA, Codigo.EVALUAR_EXCEDENTE_REGISTRADO, Codigo.CLASIFICAR_GASTOS), codigos(respuesta));
        assertEquals(5L, respuesta.recomendaciones().getFirst().categoriaId());
        assertEquals(monto("80"), respuesta.recomendaciones().getFirst().evidencias().getFirst().valor());
        assertEquals(monto("60"), respuesta.recomendaciones().get(2).evidencias().getLast().valor());
        assertNull(respuesta.recomendaciones().getLast().categoriaId());
        assertTrue(respuesta.recomendaciones().stream().allMatch(r -> !r.evidencias().isEmpty()));
    }
}
