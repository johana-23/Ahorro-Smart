package com.smartahorro.smart_ahorro_api.service;
import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class SaldoDisponibleServiceTests {
    private final DashboardFinanzasRepository repo=mock(DashboardFinanzasRepository.class);
    private final SaldoDisponibleService service=new SaldoDisponibleService(repo);
    private final LocalDate corte=LocalDate.of(2026,11,1), hoy=corte.plusDays(10);
    @Test void calculaConCorteYSaldoVigente() {
        when(repo.saldoInicial(1)).thenReturn(Optional.of(new DashboardFinanzasRepository.SaldoInicial(new BigDecimal("500.00"),corte,null)));
        when(repo.ingresosPosteriores(1,corte.plusDays(1).atStartOfDay().minusNanos(1000),hoy.atTime(12,0))).thenReturn(new BigDecimal("300"));
        when(repo.gastosPosteriores(1,corte.plusDays(1).atStartOfDay().minusNanos(1000),hoy.atTime(12,0))).thenReturn(new BigDecimal("100"));
        when(repo.efectoAportes(1,corte.plusDays(1).atStartOfDay(),hoy.atTime(12,0))).thenReturn(new BigDecimal("-150"));
        assertEquals(new BigDecimal("550.00"),service.calcular(1,hoy.atTime(12,0)).monto());
        verify(repo).saldoInicial(1);
        verify(repo).ingresosPosteriores(1,corte.plusDays(1).atStartOfDay().minusNanos(1000),hoy.atTime(12,0));
        verify(repo).gastosPosteriores(1,corte.plusDays(1).atStartOfDay().minusNanos(1000),hoy.atTime(12,0));
        verify(repo).efectoAportes(1,corte.plusDays(1).atStartOfDay(),hoy.atTime(12,0));
        verifyNoMoreInteractions(repo);
    }
    @Test void sinSaldoNoConsultaMovimientos() {
        when(repo.saldoInicial(1)).thenReturn(Optional.empty());
        assertNull(service.calcular(1,hoy.atTime(12,0)).monto());
        verify(repo).saldoInicial(1); verifyNoMoreInteractions(repo);
    }
    @Test void corteExactoUsaMovimientosPosterioresDelMismoDia() {
        var instante=corte.atTime(10,0,0,123456000);
        var ahora=corte.atTime(12,0);
        when(repo.saldoInicial(1)).thenReturn(Optional.of(new DashboardFinanzasRepository.SaldoInicial(new BigDecimal("500.00"),corte,instante)));
        when(repo.ingresosPosteriores(1,instante,ahora)).thenReturn(new BigDecimal("100"));
        when(repo.gastosPosteriores(1,instante,ahora)).thenReturn(new BigDecimal("50"));
        when(repo.efectoAportes(1,instante.plusNanos(1000),ahora)).thenReturn(new BigDecimal("-20"));
        assertEquals(new BigDecimal("530.00"),service.calcular(1,ahora).monto());
        verify(repo).hayMovimientosSinHoraEnCorte(1,corte);
        verify(repo).ingresosPosteriores(1,instante,ahora);
        verify(repo).gastosPosteriores(1,instante,ahora);
        verify(repo).efectoAportes(1,instante.plusNanos(1000),ahora);
    }
    @Test void corteExactoConHoraDesconocidaNoInventaSaldo() {
        var instante=corte.atTime(10,0);
        when(repo.saldoInicial(1)).thenReturn(Optional.of(new DashboardFinanzasRepository.SaldoInicial(new BigDecimal("500.00"),corte,instante)));
        when(repo.hayMovimientosSinHoraEnCorte(1,corte)).thenReturn(true);
        var resultado=service.calcular(1,corte.atTime(12,0));
        assertNull(resultado.monto());
        assertEquals(corte,resultado.fechaReferencia());
        verify(repo).saldoInicial(1); verify(repo).hayMovimientosSinHoraEnCorte(1,corte);
        verifyNoMoreInteractions(repo);
    }
    @Test void mismoDiaNoDuplicaMovimientos() {
        when(repo.saldoInicial(1)).thenReturn(Optional.of(new DashboardFinanzasRepository.SaldoInicial(new BigDecimal("500.00"),corte,null)));
        assertEquals(new BigDecimal("500.00"),service.calcular(1,corte.atTime(12,0)).monto());
        verify(repo).saldoInicial(1); verifyNoMoreInteractions(repo);
    }
}
