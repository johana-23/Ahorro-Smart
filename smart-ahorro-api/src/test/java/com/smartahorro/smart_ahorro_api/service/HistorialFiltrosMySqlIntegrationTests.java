package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.dto.FiltroHistorial;
import com.smartahorro.smart_ahorro_api.dto.FiltroHistorial.Tipo;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class HistorialFiltrosMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired HistorialFinancieroService historial;
    private final LocalDate dia=LocalDate.of(2026,12,6);
    private final LocalDateTime corte=dia.atTime(12,0);
    @BeforeEach void protegerBase() {
        assertEquals("smart_ahorro_ia_rbac_test",jdbc.queryForObject("SELECT DATABASE()",String.class));
    }
    private long cuenta() {
        return registration.register(new RegisterRequest("Usuario Historial",UUID.randomUUID()+"@example.invalid","ClavePrueba123"));
    }
    private void monto(String esperado,BigDecimal real) {
        assertNotNull(real); assertEquals(0,new BigDecimal(esperado).compareTo(real));
    }
    @Test void totalesFiltradosIndependientesDePaginaYPropietario() {
        long a=cuenta(), b=cuenta();
        long categoria=jdbc.queryForObject("SELECT MIN(idcategoria) FROM categoria",Long.class);
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",a,100,dia,"10:00:00");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",a,900,dia,"12:00:00.000001");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso) VALUES (?,?,?)",b,999,dia);
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,categoria_idcategoria) VALUES (?,?,?,?)",a,20,dia,categoria);
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto) VALUES (?,?,?)",a,30,dia);
        var primera=historial.consultar(a,null,null,null,1,1,corte);
        var segunda=historial.consultar(a,null,null,null,2,1,corte);
        assertEquals(dia.withDayOfMonth(1),primera.inicio()); assertEquals(corte,primera.cortePeriodo());
        assertEquals(3,primera.totalRegistros()); assertEquals(3,primera.totalPaginas());
        assertEquals(primera.totales(),segunda.totales()); assertNotEquals(primera.registros(),segunda.registros());
        monto("100",primera.totales().ingresos()); monto("50",primera.totales().gastos()); monto("50",primera.totales().balance());
        assertEquals(2,primera.totales().registrosSinHora());
        var filtrada=historial.consultar(a,dia,dia,new FiltroHistorial(null,categoria,false),1,50,corte);
        assertEquals(1,filtrada.totalRegistros()); monto("-20",filtrada.totales().balance());
        var sin=historial.consultar(a,dia,dia,new FiltroHistorial(Tipo.GASTO,null,true),1,50,corte);
        assertEquals(1,sin.totalRegistros()); monto("30",sin.totales().gastos());
        assertNull(sin.registros().getFirst().categoriaId());
        var fuera=historial.consultar(a,dia,dia,FiltroHistorial.todos(),4,1,corte);
        assertTrue(fuera.registros().isEmpty()); assertEquals(3,fuera.totalRegistros());
    }
    @Test void separaTransferenciasReservaDeclaradaYPlanificacion() {
        long a=cuenta();
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_objetivo,fecha_inicio,plazo_meses) VALUES (?,?,?,?,?)",a,"Meta",1000,dia,3);
        long meta=jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=?",Long.class,a);
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,tipo_aporte,monto,fecha_aporte) VALUES (?,?,?,?)",meta,"normal",40,corte.minusHours(2));
        long origen=jdbc.queryForObject("SELECT idaporte FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?",Long.class,meta);
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,tipo_aporte,monto,fecha_aporte,aporte_origen_idaporte,motivo_ajuste) VALUES (?,?,?,?,?,?)",meta,"reversion_aporte",10,corte.minusHours(1),origen,"Prueba");
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,tipo_aporte,monto,fecha_aporte) VALUES (?,?,?,?)",meta,"saldo_inicial",20,corte.minusHours(3));
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,fecha_fin) VALUES (?,?,?,?,?)",meta,50,"semanal",dia,dia.plusMonths(1));
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",a,125,dia,dia.atTime(6,0));
        long saldo=jdbc.queryForObject("SELECT idsaldo FROM saldo_inicial_usuario WHERE usuario_idusuario=?",Long.class,a);
        jdbc.update("INSERT INTO ajuste_saldo_inicial(saldo_inicial_usuario_idsaldo,usuario_responsable_id,monto_anterior,monto_nuevo,motivo,fecha_ajuste) VALUES (?,?,?,?,?,?)",saldo,a,100,125,"Prueba",dia.atTime(7,0));
        var r=historial.consultar(a,dia,dia,null,1,50,corte);
        assertEquals(6,r.totalRegistros()); var t=r.totales();
        monto("0",t.balance()); monto("40",t.aportesNuevos()); monto("30",t.transferenciasNetasAReserva());
        monto("20",t.variacionReservaDeclarada()); monto("100",t.saldoInicialOriginalRegistrado()); monto("25",t.diferenciaAjustesSaldoInicial());
        assertEquals(1,t.cantidadVersionesPlan()); assertEquals(0,t.aportesConOrigenInconsistente());
        var filtrada=historial.consultar(a,dia,dia,new FiltroHistorial(Tipo.REVERSION_APORTE,null,false),1,50,corte);
        monto("-10",filtrada.totales().transferenciasNetasAReserva()); assertEquals(Long.valueOf(origen),filtrada.registros().getFirst().aporteOrigenId());
    }
    @Test void validaFiltrosFechasPaginacionYVacio() {
        long a=cuenta();
        assertThrows(MovimientoException.class,()->new FiltroHistorial(Tipo.INGRESO,1L,false));
        assertThrows(MovimientoException.class,()->new FiltroHistorial(null,1L,true));
        assertThrows(MovimientoException.class,()->historial.consultar(a,dia,null,null,1,50,corte));
        assertThrows(MovimientoException.class,()->historial.consultar(a,dia,dia.plusDays(1),null,1,50,corte));
        assertThrows(MovimientoException.class,()->historial.consultar(a,dia,dia,null,0,50,corte));
        assertThrows(MovimientoException.class,()->historial.consultar(a,dia,dia,null,1,51,corte));
        var vacio=historial.consultar(a,dia,dia,null,1,50,corte);
        assertEquals(0,vacio.totalRegistros()); assertEquals(0,vacio.totalPaginas());
        assertNull(vacio.totales().saldoInicialOriginalRegistrado()); monto("0",vacio.totales().balance());
    }
}
