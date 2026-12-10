package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.CorregirAporteRequest;
import com.smartahorro.smart_ahorro_api.dto.AjustarAhorroInicialRequest;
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
class AportesCorreccionesMySqlIntegrationTests {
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


    private CorregirAporteRequest correccion(String monto) { return new CorregirAporteRequest(monto,"Corrección de prueba",clave()); }
    @Test void revertirParcialYTotalSinReactivarPlan() {
        long u=usuario(),m=meta(u),p=plan(m),q=cuota(p,hoy().plusDays(7),"80");
        long original=aportes.registrar(u,m,solicitud("80",clave(),q)).movimientoId();
        assertEquals("cumplida",metas.consultar(u,m).estadoMeta());
        assertEquals("cumplido",planes.buscar(u,p).orElseThrow().estado());
        var req=correccion("30");
        var r=aportes.revertir(u,original,req);
        assertEquals(r.movimientoId(),aportes.revertir(u,original,req).movimientoId());
        assertEquals("en_progreso",metas.consultar(u,m).estadoMeta());
        assertEquals("70.00",metas.consultar(u,m).montoActual());
        assertEquals("parcial",estado(q)); saldo(u,"50");
        assertEquals("cumplido",planes.buscar(u,p).orElseThrow().estado());
        assertEquals("CORRECCION_SUPERA_ORIGEN",assertThrows(MovimientoException.class,
                ()->aportes.revertir(u,original,correccion("51"))).codigo());
        aportes.revertir(u,original,correccion("50"));
        assertEquals("20.00",metas.consultar(u,m).montoActual());
        assertEquals("pendiente",estado(q)); saldo(u,"100");
        assertEquals(1L,normales(m));
    }
    @Test void compensacionParcialConservaCancelacionYNoDuplica() {
        long u=usuario(),m=meta(u);
        aportes.registrar(u,m,solicitud("30",clave(),null));
        aportes.cancelar(u,m,new CancelarMetaRequest(false,clave()));
        long d=aportes.devolverRetenidos(u,m,new DevolverAportesRequest("Devolver",clave())).movimientoId();
        var req=correccion("10");
        var c=aportes.compensarDevolucion(u,d,req);
        assertTrue(aportes.compensarDevolucion(u,d,req).solicitudRepetida());
        assertEquals("30.00",metas.consultar(u,m).montoActual());
        assertEquals("cancelada",metas.consultar(u,m).estadoMeta()); saldo(u,"90");
        assertEquals("CORRECCION_SUPERA_ORIGEN",assertThrows(MovimientoException.class,
                ()->aportes.compensarDevolucion(u,d,correccion("21"))).codigo());
        assertEquals(d,jdbc.queryForObject("SELECT aporte_origen_idaporte FROM aporte_meta WHERE idaporte=?",Long.class,c.movimientoId()));
        aportes.compensarDevolucion(u,d,correccion("20"));
        assertEquals("50.00",metas.consultar(u,m).montoActual()); saldo(u,"70");
    }
    @Test void ajustesInicialesSeparadosYReapertura() {
        long u=usuario(),m=meta(u),p=plan(m);
        var req=new AjustarAhorroInicialRequest("aumento","80","Declaración corregida",clave());
        aportes.ajustarAhorroInicial(u,m,req);
        assertTrue(aportes.ajustarAhorroInicial(u,m,req).solicitudRepetida());
        assertEquals("cumplida",metas.consultar(u,m).estadoMeta()); saldo(u,"100");
        aportes.ajustarAhorroInicial(u,m,new AjustarAhorroInicialRequest("disminucion","100","Corrección",clave()));
        assertEquals("0.00",metas.consultar(u,m).montoActual());
        assertEquals("en_progreso",metas.consultar(u,m).estadoMeta());
        assertEquals("cumplido",planes.buscar(u,p).orElseThrow().estado()); saldo(u,"100");
        assertEquals("AJUSTE_SUPERA_INICIAL",assertThrows(MovimientoException.class,
                ()->aportes.ajustarAhorroInicial(u,m,new AjustarAhorroInicialRequest("disminucion","1","Corrección",clave()))).codigo());
    }
    @Test void protegerOrigenPropiedadCorteYReserva() {
        long u=usuario(),m=meta(u),otro=usuario();
        long a=aportes.registrar(u,m,solicitud("30",clave(),null)).movimientoId();
        assertEquals("NOT_FOUND",assertThrows(MovimientoException.class,()->aportes.revertir(otro,a,correccion("1"))).codigo());
        assertEquals("ORIGEN_INVALIDO",assertThrows(MovimientoException.class,()->aportes.compensarDevolucion(u,a,correccion("1"))).codigo());
        // Simula un dato histórico inconsistente solo en la base de pruebas protegida.
        jdbc.update("UPDATE aporte_meta SET fecha_aporte=? WHERE idaporte=?",MovimientoFinancieroService.ahora().minusDays(2),a);
        assertEquals("CORRECCION_FUERA_CORTE",assertThrows(MovimientoException.class,()->aportes.revertir(u,a,correccion("1"))).codigo());
        assertEquals("50.00",metas.consultar(u,m).montoActual()); saldo(u,"100");
    }
    @Test void impedirDevolucionDobleYCompensacionSinFondos() {
        long u=usuario(),m=meta(u);
        long a=aportes.registrar(u,m,solicitud("30",clave(),null)).movimientoId();
        aportes.cancelar(u,m,new CancelarMetaRequest(false,clave()));
        long d=aportes.devolverRetenidos(u,m,new DevolverAportesRequest("Devolver",clave())).movimientoId();
        assertEquals("SIN_FONDOS_RETENIDOS",assertThrows(MovimientoException.class,()->aportes.revertir(u,a,correccion("1"))).codigo());
        long otra=metas.registrar(u,new MetaAhorroRequest("Otra","100",6,"0",clave())).movimientoId();
        aportes.registrar(u,otra,solicitud("100",clave(),null));
        assertEquals("SALDO_INSUFICIENTE",assertThrows(MovimientoException.class,()->aportes.compensarDevolucion(u,d,correccion("1"))).codigo());
        assertEquals("20.00",metas.consultar(u,m).montoActual()); saldo(u,"0");
    }
}
