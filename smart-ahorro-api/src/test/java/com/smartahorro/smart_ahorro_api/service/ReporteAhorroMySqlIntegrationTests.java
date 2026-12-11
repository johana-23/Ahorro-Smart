package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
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
class ReporteAhorroMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired ReporteFinancieroService reportes;
    @Autowired HistorialFinancieroService historial;
    private final LocalDateTime ahora=LocalDateTime.of(2026,12,7,12,0);
    private final LocalDate inicio=LocalDate.of(2026,11,1),fin=LocalDate.of(2026,11,30);
    @BeforeEach void protegerBase() {
        assertEquals("smart_ahorro_ia_rbac_test",jdbc.queryForObject("SELECT DATABASE()",String.class));
    }
    private long cuenta() {
        return registration.register(new RegisterRequest("Reporte Ahorro",UUID.randomUUID()+"@example.invalid","ClavePrueba123"));
    }
    private long id() { return jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class); }
    private long meta(long usuario,String estado,String reserva) {
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_objetivo,monto_actual,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)",
                usuario,"Meta reporte",new BigDecimal("1000"),new BigDecimal(reserva),inicio,3,estado);
        return id();
    }
    private long plan(long meta,String estado) {
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,fecha_fin,estado_plan) VALUES (?,?,?,?,?,?)",
                meta,new BigDecimal("100"),"mensual",inicio,fin.plusMonths(2),estado);
        return id();
    }
    private long cuota(long plan,LocalDate fecha) {
        jdbc.update("INSERT INTO aporte_programado(plan_ahorro_idplan,fecha_programada,monto_esperado) VALUES (?,?,?)",plan,fecha,new BigDecimal("100"));
        return id();
    }
    private long aporte(long meta,String tipo,String monto,LocalDateTime fecha,Long origen,Long cuota) {
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,tipo_aporte,monto,fecha_aporte,aporte_origen_idaporte,aporte_programado_idaporte_programado) VALUES (?,?,?,?,?,?)",
                meta,tipo,new BigDecimal(monto),fecha,origen,cuota);
        return id();
    }
    private void monto(String esperado,BigDecimal real) {
        assertNotNull(real); assertEquals(0,new BigDecimal(esperado).compareTo(real));
    }
    @Test void separaPeriodoDeEstadoActualYConservaCorrecciones() {
        long a=cuenta(),b=cuenta(),m=meta(a,"en_progreso","270"),c=meta(a,"cancelada","50"),otro=meta(b,"en_progreso","999");
        long p=plan(m,"activo"), q=cuota(p,inicio.plusDays(10));
        long anterior=plan(m,"finalizado"); cuota(anterior,inicio.plusDays(15));
        cuota(p,fin.plusDays(1));
        aporte(m,"saldo_inicial","100",inicio.atStartOfDay(),null,null);
        long normal=aporte(m,"normal","100",inicio.plusDays(10).atStartOfDay(),null,q);
        aporte(m,"reversion_aporte","20",inicio.plusDays(11).atStartOfDay(),normal,null);
        aporte(m,"normal","90",fin.plusDays(1).atStartOfDay(),null,null);
        // Posterior al período, pero anterior a la consulta: reduce el crédito actual de la cuota.
        aporte(m,"reversion_aporte","10",fin.plusDays(2).atStartOfDay(),normal,null);
        aporte(m,"ajuste_inicial_aumento","10",fin.atStartOfDay(),null,null);
        aporte(c,"normal","80",inicio.atStartOfDay(),null,null);
        long dev=aporte(c,"devolucion","40",fin.atStartOfDay(),null,null);
        aporte(c,"compensacion_devolucion","10",fin.atStartOfDay(),dev,null);
        aporte(otro,"normal","999",inicio.atStartOfDay(),null,null);
        var r=reportes.consultar(a,inicio,fin,ahora);
        var ahorro=r.ahorro();
        assertEquals(ahora,ahorro.consultadoEn()); assertEquals(r.resumen().cortePeriodo(),ahorro.cortePeriodo());
        monto("320",ahorro.reservaActual().total()); monto("50",ahorro.reservaActual().enMetasCanceladas());
        assertEquals(1,ahorro.reservaActual().metasEnProgreso()); assertEquals(1,ahorro.reservaActual().metasCanceladas());
        assertEquals(2,ahorro.metas().size()); assertEquals(2,ahorro.planes().size());
        var t=ahorro.movimientosPeriodo();
        assertEquals(7,t.cantidad()); monto("180",t.aportesNuevosBrutos()); monto("40",t.devolucionesBrutas());
        monto("130",t.transferenciasNetas()); monto("110",t.variacionReservaDeclarada());
        monto("0",r.resumen().balance());
        var h=historial.consultar(a,inicio,fin,null,1,50,ahora).totales();
        monto("130",h.transferenciasNetasAReserva());
        monto("110",h.variacionReservaDeclarada());
        assertEquals(0,h.aportesConOrigenInconsistente());
        var cancelada=ahorro.metas().stream().filter(x->x.id()==c).findFirst().orElseThrow();
        assertNull(cancelada.faltanteObjetivoActual()); monto("50",cancelada.movimientosPeriodo().transferenciasNetas());
        var activo=ahorro.planes().stream().filter(x->x.id()==p).findFirst().orElseThrow().cuotasPeriodo();
        assertEquals(1,activo.cantidad()); monto("100",activo.montoProgramado()); monto("70",activo.creditoActual());
        monto("30",activo.pendienteActual()); assertEquals(1,activo.cantidadVencidasActivas()); monto("30",activo.pendienteVencidoActivo());
        var cerrado=ahorro.planes().stream().filter(x->x.id()==anterior).findFirst().orElseThrow().cuotasPeriodo();
        monto("100",cerrado.pendienteActual()); monto("0",cerrado.pendienteVencidoActivo());
    }
    @Test void historialYReporteRechazanCompensacionesConOrigenInvalido() {
        long a=cuenta(), b=cuenta(), m=meta(a,"en_progreso","0"), otro=meta(b,"cancelada","0");
        var fecha=inicio.atStartOfDay();
        long normal=aporte(m,"normal","100",fecha,null,null);
        long ajeno=aporte(otro,"devolucion","80",fecha,null,null);
        aporte(m,"compensacion_devolucion","10",fecha.plusHours(1),null,null);
        aporte(m,"compensacion_devolucion","20",fecha.plusHours(2),normal,null);
        aporte(m,"compensacion_devolucion","30",fecha.plusHours(3),ajeno,null);
        var h=historial.consultar(a,inicio,fin,null,1,50,ahora);
        var r=reportes.consultar(a,inicio,fin,ahora).ahorro().movimientosPeriodo();
        assertEquals(4,h.totales().cantidadAportes());
        assertEquals(4,r.cantidad());
        assertEquals(3,h.totales().aportesConOrigenInconsistente());
        assertEquals(3,r.registrosInconsistentes());
        assertNull(h.totales().transferenciasNetasAReserva());
        assertNull(h.totales().variacionReservaDeclarada());
        assertNull(r.transferenciasNetas());
        assertNull(r.variacionReservaDeclarada());
        monto("100",h.totales().aportesNuevos());
        monto("100",r.aportesNuevosBrutos());
        assertEquals(4,historial.exportar(a,inicio,fin,null,ahora).totales().cantidadAportes());
        assertNull(historial.exportar(a,inicio,fin,null,ahora).totales().transferenciasNetasAReserva());
    }
    @Test void vacioYOrigenInconsistente() {
        long a=cuenta(); var vacio=reportes.consultar(a,inicio,fin,ahora).ahorro();
        assertTrue(vacio.metas().isEmpty()); assertTrue(vacio.planes().isEmpty()); monto("0",vacio.reservaActual().total());
        long m=meta(a,"en_progreso","0");
        aporte(m,"reversion_aporte","10",inicio.atStartOfDay(),null,null);
        var r=reportes.consultar(a,inicio,fin,ahora).ahorro();
        assertEquals(1,r.movimientosPeriodo().registrosInconsistentes()); assertNull(r.movimientosPeriodo().transferenciasNetas());
        assertNull(r.movimientosPeriodo().variacionReservaDeclarada());
        assertEquals(1,r.metas().getFirst().movimientosPeriodo().registrosInconsistentes());
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?",Long.class,a));
    }
    @Test void multicriterioMetaEstadoPlanYReservaGlobal() {
        long a=cuenta(),b=cuenta(),m=meta(a,"en_progreso","100"),c=meta(a,"cancelada","50"),otro=meta(b,"en_progreso","999");
        long activo=plan(m,"activo");plan(m,"finalizado");plan(c,"finalizado");plan(otro,"activo");
        aporte(m,"normal","40",inicio.atStartOfDay(),null,null);
        aporte(m,"normal","10",inicio.atStartOfDay(),null,null);
        aporte(c,"normal","80",inicio.atStartOfDay(),null,null);
        aporte(otro,"normal","999",inicio.atStartOfDay(),null,null);
        var filtro=new com.smartahorro.smart_ahorro_api.dto.FiltroHistorial(null,null,false,
                java.util.List.of(com.smartahorro.smart_ahorro_api.dto.FiltroHistorial.Tipo.NORMAL,com.smartahorro.smart_ahorro_api.dto.FiltroHistorial.Tipo.VERSION_PLAN),
                java.util.List.of(),false,java.util.List.of(),null,java.util.List.of(m,otro),new BigDecimal("20"),null,null,"recientes",
                java.util.List.of("en_progreso"),java.util.List.of("activo"));
        var r=reportes.consultar(a,inicio,fin,filtro,ahora);
        var h=historial.consultar(a,inicio,fin,filtro,1,50,ahora);
        assertEquals(2,h.totalRegistros()); assertEquals(1,h.totales().cantidadAportes());
        monto("40",h.totales().transferenciasNetasAReserva());
        monto("40",r.ahorro().movimientosPeriodo().transferenciasNetas());
        monto("150",r.ahorro().reservaActual().total());
        assertEquals(1,r.ahorro().metas().size());assertEquals(m,r.ahorro().metas().getFirst().id());
        assertEquals(1,r.ahorro().planes().size());assertEquals(activo,r.ahorro().planes().getFirst().id());
        assertFalse(r.opciones().metas().stream().anyMatch(x->x.id()==otro));
    }

}
