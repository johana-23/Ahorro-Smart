package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse.Estado;
import com.smartahorro.smart_ahorro_api.entity.Perfil;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CapacidadAhorroServiceTests {
    private final CapacidadAhorroService servicio = new CapacidadAhorroService();

    private Perfil perfil(String ingresos, String gastos, String compromisos) {
        var perfil = new Perfil(1L, new BigDecimal(ingresos), new BigDecimal(gastos));
        if (compromisos != null) perfil.actualizarCompromisos(new BigDecimal(compromisos));
        return perfil;
    }

    @Test void datosIncompletosNoEquivalenACero() {
        assertEquals(Estado.INCOMPLETA, servicio.calcular(null).estado());
        var resultado = servicio.calcular(perfil("100", "20", null));
        assertEquals(Estado.INCOMPLETA, resultado.estado());
        assertNull(resultado.capacidadMensual());
    }

    @Test void calculaConPrecisionYCompromisosAdicionales() {
        var resultado = servicio.calcular(perfil("2000000.10", "1200000.05", "200000.02"));
        assertEquals(Estado.POSITIVA, resultado.estado());
        assertEquals(new BigDecimal("600000.03"), resultado.capacidadMensual());
    }

    @Test void distingueCeroDeNegativoYConservaElSigno() {
        var cero = servicio.calcular(perfil("100", "80", "20"));
        assertEquals(Estado.CERO, cero.estado());
        assertEquals(new BigDecimal("0.00"), cero.capacidadMensual());
        var negativo = servicio.calcular(perfil("100", "80", "20.01"));
        assertEquals(Estado.NEGATIVA, negativo.estado());
        assertEquals(new BigDecimal("-0.01"), negativo.capacidadMensual());
    }

    @Test void admiteCeroYConservaCompromisosOmitidos() {
        var perfil = perfil("100", "20", "5");
        perfil.actualizarCompromisos(null);
        assertEquals(new BigDecimal("75.00"), servicio.calcular(perfil).capacidadMensual());
        perfil.actualizarCompromisos(BigDecimal.ZERO);
        assertEquals(new BigDecimal("80.00"), servicio.calcular(perfil).capacidadMensual());
    }
}
