package com.smartahorro.smart_ahorro_api.service;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;
class ReglasDashboardTests {
    private BigDecimal n(String s) { return new BigDecimal(s); }
    @Test void saldoReal() { assertEquals(n("550000.00"), ReglasDashboard.saldo(n("500000"),n("300000"),n("100000"),n("-150000"))); }
    @Test void sinSaldoInicial() { assertNull(ReglasDashboard.saldo(null,n("300"),n("0"),n("0"))); }
    @Test void saldoNegativoNoSeOculta() { assertEquals(n("-10.00"),ReglasDashboard.saldo(n("0"),n("0"),n("10"),n("0"))); }
    @Test void semaforoLimites() {
        assertEquals("rojo",ReglasDashboard.color(n("96"),n("300"),3));
        assertEquals("amarillo",ReglasDashboard.color(n("100"),n("300"),3));
        assertEquals("amarillo",ReglasDashboard.color(n("296"),n("300"),3));
        assertEquals("verde",ReglasDashboard.color(n("300"),n("300"),3));
        assertEquals("indeterminado",ReglasDashboard.color(n("300"),n("0"),3));
        assertEquals("indeterminado",ReglasDashboard.color(n("300"),n("300"),0));
    }
    @Test void plantaLimites() {
        var now=LocalDateTime.of(2026,12,1,12,0);
        assertEquals("sin_metas",ReglasDashboard.planta(false,now,now));
        assertEquals("sin_aportes",ReglasDashboard.planta(true,null,now));
        assertEquals("floreciendo",ReglasDashboard.planta(true,now.minusHours(48).plusSeconds(1),now));
        assertEquals("marchitandose",ReglasDashboard.planta(true,now.minusHours(48),now));
        assertEquals("marchitandose",ReglasDashboard.planta(true,now.minusHours(72).plusSeconds(1),now));
        assertEquals("necesita_agua",ReglasDashboard.planta(true,now.minusHours(72),now));
    }
    @Test void plantaProximoCambioConPrecisionDeMicrosegundos() {
        var ultimo = LocalDateTime.of(2026, 12, 1, 12, 0, 0, 123_456_000);
        var h48 = ultimo.plusHours(48);
        var h72 = ultimo.plusHours(72);
        assertEquals("floreciendo", ReglasDashboard.planta(true, ultimo, h48.minusNanos(1000)));
        assertEquals(h48, ReglasDashboard.proximoCambioPlanta(true, ultimo, h48.minusNanos(1000)));
        assertEquals("marchitandose", ReglasDashboard.planta(true, ultimo, h48));
        assertEquals(h72, ReglasDashboard.proximoCambioPlanta(true, ultimo, h48));
        assertEquals("marchitandose", ReglasDashboard.planta(true, ultimo, h72.minusNanos(1000)));
        assertEquals(h72, ReglasDashboard.proximoCambioPlanta(true, ultimo, h72.minusNanos(1000)));
        assertEquals("necesita_agua", ReglasDashboard.planta(true, ultimo, h72));
        assertNull(ReglasDashboard.proximoCambioPlanta(true, ultimo, h72));
        assertNull(ReglasDashboard.proximoCambioPlanta(false, ultimo, h48));
        assertNull(ReglasDashboard.proximoCambioPlanta(true, null, h48));
        assertEquals("sin_aportes", ReglasDashboard.planta(true, ultimo, ultimo.minusNanos(1000)));
        assertNull(ReglasDashboard.proximoCambioPlanta(true, ultimo, ultimo.minusNanos(1000)));
    }
}
