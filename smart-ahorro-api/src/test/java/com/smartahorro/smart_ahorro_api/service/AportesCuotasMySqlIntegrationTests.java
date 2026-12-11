package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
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
class AportesCuotasMySqlIntegrationTests {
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

    @Test void parcialTotalYReintento() {
        long u=usuario(),m=meta(u),p=plan(m),q=cuota(p,hoy().plusDays(7),"40");
        String k=clave(); var a=aportes.registrar(u,m,solicitud("15",k,q));
        assertEquals("parcial",estado(q)); saldo(u,"85");
        assertTrue(aportes.registrar(u,m,solicitud("15.00",k,q)).solicitudRepetida());
        assertEquals(1L,normales(m));
        var c=planes.cuotas(u,p).getFirst(); assertEquals(0,new BigDecimal("15").compareTo(c.montoRegistrado()));
        assertEquals(0,new BigDecimal("25").compareTo(c.montoPendiente()));
        assertEquals("IDEMPOTENCIA_CONFLICTO",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("15",k,null))).codigo());
        assertEquals("APORTE_SUPERA_CUOTA",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("26",clave(),q))).codigo());
        aportes.registrar(u,m,solicitud("25",clave(),q));
        assertEquals("cumplido",estado(q)); saldo(u,"60"); assertEquals("60.00",metas.consultar(u,m).montoActual());
        assertEquals(q,jdbc.queryForObject("SELECT aporte_programado_idaporte_programado FROM aporte_meta WHERE idaporte=?",Long.class,a.movimientoId()));
    }
    @Test void vencidaYLibreNoPagaCuota() {
        long u=usuario(),m=meta(u),p=plan(m),q=cuota(p,hoy().minusDays(1),"40");
        assertEquals("vencido",planes.cuotas(u,p).getFirst().estado());
        assertEquals("pendiente",estado(q)); // GET no escribe.
        aportes.registrar(u,m,solicitud("10",clave(),null));
        assertEquals(0,planes.cuotas(u,p).getFirst().montoRegistrado().signum());
        aportes.registrar(u,m,solicitud("10",clave(),q));
        assertEquals("vencido",estado(q)); assertEquals(0,new BigDecimal("30").compareTo(planes.cuotas(u,p).getFirst().montoPendiente()));
        aportes.registrar(u,m,solicitud("30",clave(),q)); assertEquals("cumplido",estado(q)); saldo(u,"50");
    }
    @Test void propiedadYPlanInactivo() {
        long u=usuario(),m=meta(u),p=plan(m),q=cuota(p,hoy(),"40"),otro=usuario(),ajena=meta(otro),otra=meta(u);
        assertEquals("NOT_FOUND",assertThrows(MovimientoException.class,()->aportes.registrar(otro,ajena,solicitud("1",clave(),q))).codigo());
        assertEquals("NOT_FOUND",assertThrows(MovimientoException.class,()->aportes.registrar(u,otra,solicitud("1",clave(),q))).codigo());
        jdbc.update("UPDATE plan_ahorro SET estado_plan='pausado' WHERE idplan=?",p);
        assertEquals("PLAN_NO_ACTIVO",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("1",clave(),q))).codigo());
        assertEquals(0L,normales(m)); saldo(u,"100");
    }
    @Test void ultimoAporteCumpleCuotaMetaYPlan() {
        long u=usuario(),m=meta(u),p=plan(m),q=cuota(p,hoy(),"80"),otra=cuota(p,hoy().plusDays(7),"10");
        var k=clave(); var a=aportes.registrar(u,m,solicitud("80",k,q));
        assertEquals("cumplido",estado(q)); assertEquals("pendiente",estado(otra));
        assertEquals("cumplida",metas.consultar(u,m).estadoMeta()); assertEquals("cumplido",planes.buscar(u,p).orElseThrow().estado()); saldo(u,"20");
        assertEquals(a.movimientoId(),aportes.registrar(u,m,solicitud("80",k,q)).movimientoId());
        assertEquals(1L,normales(m));
    }
    @Test void fallaDeCumplimientoRevierteCuotaYAporte() {
        long u=usuario(),m=meta(u),p=plan(m),q=cuota(p,hoy(),"80");
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,estado_plan) VALUES (?,?,'mensual',?,'activo')",m,new BigDecimal("1.00"),hoy());
        assertEquals("PLANES_ACTIVOS_INCONSISTENTES",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("80",clave(),q))).codigo());
        assertEquals("pendiente",estado(q)); assertEquals(0L,normales(m)); assertEquals("20.00",metas.consultar(u,m).montoActual()); saldo(u,"100");
    }
}
