package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.RegistrarAporteRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

/** Datos sintéticos; las pruebas no se ejecutan sobre la base de desarrollo. */
@SpringBootTest
class AportesRegistroMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired MetaAhorroService metas;
    @Autowired AporteMetaService aportes;
    @Autowired SaldoDisponibleService saldos;

    @BeforeEach void proteger() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private String clave() { return UUID.randomUUID().toString(); }
    private long usuario() {
        return registro.register(new RegisterRequest("Usuario Aportes", "aportes-"+clave()+"@example.invalid", "ClavePrueba123"));
    }
    private void saldoInicial(long usuario, String saldo, boolean historicoHoy) {
        var fecha = MovimientoFinancieroService.ahora().minusDays(historicoHoy ? 0 : 1);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",
                usuario, new BigDecimal(saldo), fecha.toLocalDate(), historicoHoy ? null : fecha);
    }
    private long meta(long usuario, String inicial) {
        return metas.registrar(usuario, new MetaAhorroRequest("Viaje", "100", 6, inicial, clave())).movimientoId();
    }
    private RegistrarAporteRequest solicitud(String monto, String key) {
        return new RegistrarAporteRequest(monto, "Aporte libre", key);
    }
    private void saldo(long usuario, String valor) {
        assertEquals(0, new BigDecimal(valor).compareTo(saldos.calcular(usuario, MovimientoFinancieroService.ahora()).monto()));
    }
    private long cantidad(long meta) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=? AND tipo_aporte='normal'", Long.class, meta);
    }
    @Test void transferenciaExactaEIdempotencia() {
        long u=usuario(); saldoInicial(u,"80",false); long m=meta(u,"20");
        String k=clave(); var a=aportes.registrar(u,m,solicitud("15.50",k));
        var b=aportes.registrar(u,m,solicitud("15.5",k));
        assertFalse(a.solicitudRepetida()); assertTrue(b.solicitudRepetida());
        assertEquals(a.movimientoId(),b.movimientoId()); assertEquals(1L,cantidad(m));
        assertEquals("35.50",metas.consultar(u,m).montoActual()); saldo(u,"64.50");
        assertEquals("IDEMPOTENCIA_CONFLICTO",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("16",k))).codigo());
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso WHERE usuario_idusuario=?",Long.class,u));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM gasto WHERE usuario_idusuario=?",Long.class,u));
    }
    @Test void rechazaSinFondosFueraDeCorteYMetaAjena() {
        long u=usuario(); long m=meta(u,"20"); long otro=usuario();
        assertEquals("SALDO_NO_CONFIGURADO",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("1",clave()))).codigo());
        saldoInicial(u,"10",false);
        assertEquals("SALDO_INSUFICIENTE",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("11",clave()))).codigo());
        assertEquals("APORTE_SUPERA_OBJETIVO",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("81",clave()))).codigo());
        assertEquals("NOT_FOUND",assertThrows(MovimientoException.class,()->aportes.registrar(otro,m,solicitud("1",clave()))).codigo());
        long v=usuario(); saldoInicial(v,"100",true); long n=meta(v,"0");
        assertEquals("APORTE_FUERA_CORTE",assertThrows(MovimientoException.class,()->aportes.registrar(v,n,solicitud("1",clave()))).codigo());
        assertEquals(0L,cantidad(m)); assertEquals(0L,cantidad(n)); saldo(u,"10"); saldo(v,"100");
    }
    @Test void cumplimientoConservaPlanYReintento() {
        long u=usuario(); saldoInicial(u,"80",false); long m=meta(u,"20");
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,estado_plan) VALUES (?,?,'mensual',?,'activo')",m,new BigDecimal("20.00"),MovimientoFinancieroService.ahora().toLocalDate());
        long p=jdbc.queryForObject("SELECT idplan FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=?",Long.class,m);
        jdbc.update("INSERT INTO aporte_programado(plan_ahorro_idplan,fecha_programada,monto_esperado,estado) VALUES (?,?,?,'pendiente')",p,MovimientoFinancieroService.ahora().toLocalDate().plusMonths(1),new BigDecimal("20.00"));
        String k=clave(); var a=aportes.registrar(u,m,solicitud("80",k));
        assertEquals("cumplida",metas.consultar(u,m).estadoMeta()); saldo(u,"0");
        assertEquals("cumplido",jdbc.queryForObject("SELECT estado_plan FROM plan_ahorro WHERE idplan=?",String.class,p));
        assertEquals("pendiente",jdbc.queryForObject("SELECT estado FROM aporte_programado WHERE plan_ahorro_idplan=?",String.class,p));
        assertEquals(a.movimientoId(),aportes.registrar(u,m,solicitud("80",k)).movimientoId());
        assertEquals(1L,cantidad(m));
        assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("1",clave())));
    }
    @Test void reservaInconsistenteNoEsCorregidaSilenciosamente() {
        long u=usuario(); saldoInicial(u,"100",false); long m=meta(u,"20");
        jdbc.update("UPDATE meta_ahorro SET monto_actual=21 WHERE idmeta_ahorro=?",m);
        assertEquals("RESERVA_INCONSISTENTE",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("10",clave()))).codigo());
        assertEquals(0L,cantidad(m)); assertEquals("21.00",metas.consultar(u,m).montoActual()); saldo(u,"100");
    }
    @Test void errorAlCumplirRevierteAporteYReserva() {
        long u=usuario(); saldoInicial(u,"80",false); long m=meta(u,"20");
        for(int i=0;i<2;i++) jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,estado_plan) VALUES (?,?,'mensual',?,'activo')",m,new BigDecimal("20.00"),MovimientoFinancieroService.ahora().toLocalDate());
        assertEquals("PLANES_ACTIVOS_INCONSISTENTES",assertThrows(MovimientoException.class,()->aportes.registrar(u,m,solicitud("80",clave()))).codigo());
        assertEquals(0L,cantidad(m)); assertEquals("20.00",metas.consultar(u,m).montoActual()); saldo(u,"80");
        assertEquals(2L,jdbc.queryForObject("SELECT COUNT(*) FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=? AND estado_plan='activo'",Long.class,m));
    }
}
