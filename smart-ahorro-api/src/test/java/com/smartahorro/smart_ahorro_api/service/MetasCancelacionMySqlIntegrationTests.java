package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.CancelarMetaRequest;
import com.smartahorro.smart_ahorro_api.dto.DevolverAportesRequest;
import com.smartahorro.smart_ahorro_api.dto.RegistrarAporteRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class MetasCancelacionMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired MetaAhorroService metas;
    @Autowired AporteMetaService aportes;
    @Autowired PlanAhorroRepository planes;
    @Autowired SaldoDisponibleService saldos;

    @BeforeEach void proteger() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private String clave() { return UUID.randomUUID().toString(); }
    private long usuario() {
        long u=registro.register(new RegisterRequest("Usuario Cuotas", "cuotas-"+clave()+"@example.invalid", "ClavePrueba123"));
        var corte=MovimientoFinancieroService.ahora().minusDays(1);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",
                u,new BigDecimal("100.00"),corte.toLocalDate(),corte);
        return u;
    }
    private long meta(long u) {
        return metas.registrar(u,new MetaAhorroRequest("Viaje","100",6,"20",clave())).movimientoId();
    }
    private long plan(long m) {
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,estado_plan) VALUES (?,?,'mensual',?,'activo')",
                m,new BigDecimal("40.00"),MovimientoFinancieroService.ahora().toLocalDate().minusMonths(1));
        return jdbc.queryForObject("SELECT idplan FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=? AND estado_plan='activo'",Long.class,m);
    }
    private long cuota(long p, LocalDate fecha, String monto) {
        jdbc.update("INSERT INTO aporte_programado(plan_ahorro_idplan,fecha_programada,monto_esperado,estado) VALUES (?,?,?,'pendiente')",p,fecha,new BigDecimal(monto));
        return jdbc.queryForObject("SELECT idaporte_programado FROM aporte_programado WHERE plan_ahorro_idplan=? AND fecha_programada=?",Long.class,p,fecha);
    }
    private RegistrarAporteRequest solicitud(String monto,String k,Long q) { return new RegistrarAporteRequest(monto,"Pago",k,q); }
    private LocalDate hoy() { return MovimientoFinancieroService.ahora().toLocalDate(); }
    private String estado(long q) { return jdbc.queryForObject("SELECT estado FROM aporte_programado WHERE idaporte_programado=?",String.class,q); }
    private void saldo(long u,String valor) { assertEquals(0,new BigDecimal(valor).compareTo(saldos.calcular(u,MovimientoFinancieroService.ahora()).monto())); }
    private long normales(long m) { return jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=? AND tipo_aporte='normal'",Long.class,m); }

    private long devoluciones(long m) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=? AND tipo_aporte='devolucion'",Long.class,m);
    }
    @Test void cancelarConservandoYDevolverPosteriormente() {
        long u=usuario(),m=meta(u),p=plan(m),q=cuota(p,hoy().plusDays(7),"40");
        aportes.registrar(u,m,solicitud("15",clave(),q));
        String k=clave();
        var confirmacion=aportes.cancelar(u,m,new CancelarMetaRequest(false,k));
        assertEquals(m,confirmacion.movimientoId());
        assertEquals("cancelada",metas.consultar(u,m).estadoMeta());
        assertEquals("35.00",metas.consultar(u,m).montoActual());
        assertEquals("finalizado",planes.buscar(u,p).orElseThrow().estado());
        assertEquals("parcial",estado(q)); saldo(u,"85");
        assertEquals(0L,devoluciones(m));
        assertTrue(aportes.cancelar(u,m,new CancelarMetaRequest(false,k)).solicitudRepetida());
        assertEquals("IDEMPOTENCIA_CONFLICTO",assertThrows(MovimientoException.class,
                ()->aportes.cancelar(u,m,new CancelarMetaRequest(true,k))).codigo());
        var solicitud=new DevolverAportesRequest("Fondos retenidos",clave());
        var d=aportes.devolverRetenidos(u,m,solicitud);
        assertEquals(d.movimientoId(),aportes.devolverRetenidos(u,m,solicitud).movimientoId());
        assertEquals("20.00",metas.consultar(u,m).montoActual());
        assertEquals("cancelada",metas.consultar(u,m).estadoMeta());
        assertEquals(1L,devoluciones(m)); saldo(u,"100");
        assertEquals("parcial",estado(q));
        assertEquals("SIN_FONDOS_RETENIDOS",assertThrows(MovimientoException.class,
                ()->aportes.devolverRetenidos(u,m,new DevolverAportesRequest("Otra",clave()))).codigo());
    }
    @Test void cancelarDevolviendoSoloAportesNuevos() {
        long u=usuario(),m=meta(u),p=plan(m);
        aportes.registrar(u,m,solicitud("30",clave(),null));
        var req=new CancelarMetaRequest(true,clave());
        assertFalse(aportes.cancelar(u,m,req).solicitudRepetida());
        assertTrue(aportes.cancelar(u,m,req).solicitudRepetida());
        assertEquals("20.00",metas.consultar(u,m).montoActual());
        assertEquals("cancelada",metas.consultar(u,m).estadoMeta());
        assertEquals("finalizado",planes.buscar(u,p).orElseThrow().estado());
        assertEquals(1L,normales(m)); assertEquals(1L,devoluciones(m)); saldo(u,"100");
        assertEquals("META_NO_ACTIVA",assertThrows(MovimientoException.class,
                ()->aportes.registrar(u,m,solicitud("1",clave(),null))).codigo());
    }
    @Test void cancelarSinAportesNuevosYProtegerPropiedad() {
        long u=usuario(),m=meta(u),otro=usuario();
        var req=new CancelarMetaRequest(true,clave());
        assertEquals("NOT_FOUND",assertThrows(MovimientoException.class,()->aportes.cancelar(otro,m,req)).codigo());
        assertEquals("META_NO_CANCELADA",assertThrows(MovimientoException.class,
                ()->aportes.devolverRetenidos(u,m,new DevolverAportesRequest("Motivo",clave()))).codigo());
        aportes.cancelar(u,m,req);
        assertEquals("20.00",metas.consultar(u,m).montoActual());
        assertEquals(0L,devoluciones(m)); saldo(u,"100");
        assertEquals("NOT_FOUND",assertThrows(MovimientoException.class,
                ()->aportes.devolverRetenidos(otro,m,new DevolverAportesRequest("Motivo",clave()))).codigo());
    }
    @Test void noAcreditarAportesPreviosAlCorte() {
        long u=usuario(),m=meta(u),p=plan(m);
        aportes.registrar(u,m,solicitud("30",clave(),null));
        // Simula una inconsistencia histórica sin tocar el corte inmutable.
        jdbc.update("UPDATE aporte_meta SET fecha_aporte=? WHERE meta_ahorro_idmeta_ahorro=? AND tipo_aporte='normal'",
                MovimientoFinancieroService.ahora().minusDays(2),m);
        assertEquals("DEVOLUCION_FUERA_CORTE",assertThrows(MovimientoException.class,
                ()->aportes.cancelar(u,m,new CancelarMetaRequest(true,clave()))).codigo());
        assertEquals("en_progreso",metas.consultar(u,m).estadoMeta());
        assertEquals("activo",planes.buscar(u,p).orElseThrow().estado());
        assertEquals(0L,devoluciones(m)); saldo(u,"100");
        aportes.cancelar(u,m,new CancelarMetaRequest(false,clave()));
        assertEquals("DEVOLUCION_FUERA_CORTE",assertThrows(MovimientoException.class,
                ()->aportes.devolverRetenidos(u,m,new DevolverAportesRequest("Motivo",clave()))).codigo());
        assertEquals("50.00",metas.consultar(u,m).montoActual());
    }
    @Test void planesActivosInconsistentesImpidenCancelar() {
        long u=usuario(),m=meta(u),p=plan(m);
        aportes.registrar(u,m,solicitud("30",clave(),null));
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,estado_plan) VALUES (?,?,'mensual',?,'activo')",m,new BigDecimal("1.00"),hoy());
        assertEquals("PLANES_ACTIVOS_INCONSISTENTES",assertThrows(MovimientoException.class,
                ()->aportes.cancelar(u,m,new CancelarMetaRequest(true,clave()))).codigo());
        assertEquals("en_progreso",metas.consultar(u,m).estadoMeta());
        assertEquals("50.00",metas.consultar(u,m).montoActual());
        assertEquals("activo",planes.buscar(u,p).orElseThrow().estado());
        assertEquals(0L,devoluciones(m)); saldo(u,"70");
    }
}
