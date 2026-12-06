package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import java.math.BigDecimal;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService.*;

class MovimientoFinancieroServiceTests {
    private final MovimientoFinancieroService service=new MovimientoFinancieroService(mock(UserRepository.class),mock(DashboardFinanzasRepository.class),mock(SaldoDisponibleService.class));
    private final LocalDate fecha=LocalDate.of(2026,12,1);
    private final LocalDateTime corte=fecha.atTime(10,0,0,123456000), hoy=fecha.atTime(18,0);
    private BigDecimal dinero(String s) {return new BigDecimal(s);}
    private Estado estado(String saldo) { return new Estado(new DashboardFinanzasRepository.SaldoInicial(dinero("500"),fecha,corte),saldo==null?null:dinero(saldo),hoy); }
    private Movimiento movimiento(String monto,LocalDateTime instante,boolean gasto) {return new Movimiento(dinero(monto),instante.toLocalDate(),instante.toLocalTime(),gasto);}
    @Test void corteDistingueMicrosegundoAnteriorIgualYPosterior() {
        assertEquals(0,efecto(estado("500"),movimiento("100",corte.minusNanos(1000),false)).signum());
        assertEquals(0,efecto(estado("500"),movimiento("100",corte,true)).signum());
        assertEquals(dinero("100"),efecto(estado("500"),movimiento("100",corte.plusNanos(1000),false)));
        assertEquals(dinero("-100"),efecto(estado("500"),movimiento("100",corte.plusNanos(1000),true)));
        assertNull(efecto(estado(null),new Movimiento(dinero("100"),fecha,null,true)));
    }
    @Test void fondosYExcepcionHistorica() {
        assertDoesNotThrow(()->service.validarNuevoGasto(estado("0"),movimiento("999",corte,true)));
        assertDoesNotThrow(()->service.validarNuevoGasto(estado("100"),movimiento("100",hoy,true)));
        assertEquals("SALDO_INSUFICIENTE",assertThrows(MovimientoException.class,()->service.validarNuevoGasto(estado("100"),movimiento("100.01",hoy,true))).codigo());
        assertEquals("SALDO_NO_CONFIGURADO",assertThrows(MovimientoException.class,()->service.validarNuevoGasto(new Estado(null,null,hoy),movimiento("1",corte,true))).codigo());
        assertDoesNotThrow(()->service.validarNuevoGasto(estado(null),movimiento("999",corte,true)));
        assertThrows(MovimientoException.class,()->service.validarNuevoGasto(estado(null),movimiento("1",hoy,true)));
    }
    @Test void modificacionesNoGeneranNiAgravanNegativos() {
        var gasto=movimiento("100",hoy,true);
        assertDoesNotThrow(()->service.validarCambio(estado("-100"),gasto,movimiento("50",hoy,true)));
        assertDoesNotThrow(()->service.validarCambio(estado("-100"),gasto,gasto));
        assertThrows(MovimientoException.class,()->service.validarCambio(estado("-100"),gasto,movimiento("101",hoy,true)));
        assertThrows(MovimientoException.class,()->service.validarCambio(estado("99"),movimiento("100",hoy,false),null));
        assertThrows(MovimientoException.class,()->service.validarCambio(estado("99"),movimiento("100",corte,true),movimiento("100",hoy,true)));
        assertDoesNotThrow(()->service.validarCambio(estado(null),gasto,null));
        assertThrows(MovimientoException.class,()->service.validarCambio(estado(null),new Movimiento(dinero("100"),fecha,null,true),null));
    }
    @Test void montoYTiempoValidos() {
        for(String s:new String[]{"0","-1","1.001","10000000000","1e2","x"}) assertThrows(MovimientoException.class,()->monto(s));
        assertEquals(dinero("9999999999.99"),monto("9999999999.99"));
        assertThrows(MovimientoException.class,()->validarMomento(fecha,hoy.toLocalTime().plusNanos(1000),hoy));
        assertThrows(MovimientoException.class,()->validarMomento(fecha.plusDays(1),LocalTime.MIDNIGHT,hoy));
        assertThrows(MovimientoException.class,()->validarMomento(fecha,corte.toLocalTime().plusNanos(1),hoy));
        assertDoesNotThrow(()->validarMomento(fecha,corte.toLocalTime(),hoy));
    }
    @Test void compatibilidadHistoricaSinHoraDeCorte() {
        var e=new Estado(new DashboardFinanzasRepository.SaldoInicial(dinero("500"),fecha,null),dinero("500"),hoy.plusDays(1));
        assertEquals(0,efecto(e,movimiento("100",fecha.atTime(23,0),false)).signum());
        assertEquals(dinero("100"),efecto(e,movimiento("100",fecha.plusDays(1).atStartOfDay(),false)));
        assertEquals(0,efecto(e,movimiento("100",hoy.plusDays(1).plusHours(1),false)).signum());
    }
}
