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
        when(repo.saldoInicial(1)).thenReturn(Optional.of(new DashboardFinanzasRepository.SaldoInicial(new BigDecimal("500.00"),corte)));
        when(repo.ingresos(1,corte.plusDays(1),hoy)).thenReturn(new BigDecimal("300"));
        when(repo.gastos(1,corte.plusDays(1),hoy)).thenReturn(new BigDecimal("100"));
        when(repo.efectoAportes(1,corte.plusDays(1).atStartOfDay(),hoy.atTime(12,0))).thenReturn(new BigDecimal("-150"));
        assertEquals(new BigDecimal("550.00"),service.calcular(1,hoy.atTime(12,0)).monto());
        verify(repo).saldoInicial(1);
        verify(repo).ingresos(1,corte.plusDays(1),hoy);
        verify(repo).gastos(1,corte.plusDays(1),hoy);
        verify(repo).efectoAportes(1,corte.plusDays(1).atStartOfDay(),hoy.atTime(12,0));
        verifyNoMoreInteractions(repo);
    }
    @Test void sinSaldoNoConsultaMovimientos() {
        when(repo.saldoInicial(1)).thenReturn(Optional.empty());
        assertNull(service.calcular(1,hoy.atTime(12,0)).monto());
        verify(repo).saldoInicial(1); verifyNoMoreInteractions(repo);
    }
    @Test void mismoDiaNoDuplicaMovimientos() {
        when(repo.saldoInicial(1)).thenReturn(Optional.of(new DashboardFinanzasRepository.SaldoInicial(new BigDecimal("500.00"),corte)));
        assertEquals(new BigDecimal("500.00"),service.calcular(1,corte.atTime(12,0)).monto());
        verify(repo).saldoInicial(1); verifyNoMoreInteractions(repo);
    }
}
