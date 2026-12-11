package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.dto.RegistroHistorialResponse;
import com.smartahorro.smart_ahorro_api.dto.RegistroHistorialResponse.Fuente;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.HistorialFinancieroRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
class HistorialFinancieroMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired HistorialFinancieroRepository historial;
    private final LocalDate dia = LocalDate.of(2026,12,6);
    private final LocalDateTime corte = dia.atTime(12,0);

    @BeforeEach void protegerBase() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private long cuenta() {
        return registration.register(new RegisterRequest("Usuario Historial", UUID.randomUUID()+"@example.invalid", "ClavePrueba123"));
    }
    private long meta(long usuario) {
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_objetivo,fecha_inicio,plazo_meses) VALUES (?,?,?,?,?)",
                usuario,"Meta de prueba",1000,dia.minusDays(2),3);
        return jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=?",Long.class,usuario);
    }
    private long aporte(long meta,String tipo,Long origen,Long cuota,LocalDateTime fecha) {
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,tipo_aporte,monto,fecha_aporte,aporte_origen_idaporte,aporte_programado_idaporte_programado,motivo_ajuste) VALUES (?,?,?,?,?,?,?)",
                meta,tipo,10,fecha,origen,cuota,"Motivo de prueba");
        return jdbc.queryForObject("SELECT MAX(idaporte) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?",Long.class,meta);
    }
    private void monto(String esperado,BigDecimal real) {
        assertNotNull(real); assertEquals(0,new BigDecimal(esperado).compareTo(real));
    }
    @Test void unificaFuentesSinMezclarPropietariosNiMontosPlanificados() {
        long a=cuenta(), b=cuenta(), m=meta(a), ajena=meta(b);
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso,origen_ingreso) VALUES (?,?,?,?,?)",a,100,dia,"12:00:00","Salario");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",b,999,dia,null);
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto) VALUES (?,?,?,?)",a,20,dia,null);
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,fecha_fin,estado_plan) VALUES (?,?,?,?,?,?)",m,35,"semanal",dia,dia.plusMonths(1),"pausado");
        long plan=jdbc.queryForObject("SELECT idplan FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=?",Long.class,m);
        jdbc.update("INSERT INTO aporte_programado(plan_ahorro_idplan,fecha_programada,monto_esperado) VALUES (?,?,?)",plan,dia,35);
        long cuota=jdbc.queryForObject("SELECT idaporte_programado FROM aporte_programado WHERE plan_ahorro_idplan=?",Long.class,plan);
        long inicial=aporte(m,"saldo_inicial",null,null,corte.minusHours(5));
        long normal=aporte(m,"normal",null,cuota,corte.minusHours(4));
        long devolucion=aporte(m,"devolucion",null,null,corte.minusHours(3));
        aporte(m,"reversion_aporte",normal,cuota,corte.minusHours(2));
        aporte(m,"compensacion_devolucion",devolucion,null,corte.minusHours(1));
        aporte(m,"ajuste_inicial_aumento",inicial,null,corte.minusMinutes(2));
        aporte(m,"ajuste_inicial_disminucion",inicial,null,corte.minusMinutes(1));
        aporte(ajena,"normal",null,null,corte.minusHours(1));
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",a,150,dia,dia.atTime(6,0));
        long saldo=jdbc.queryForObject("SELECT idsaldo FROM saldo_inicial_usuario WHERE usuario_idusuario=?",Long.class,a);
        jdbc.update("INSERT INTO ajuste_saldo_inicial(saldo_inicial_usuario_idsaldo,usuario_responsable_id,monto_anterior,monto_nuevo,motivo,fecha_ajuste) VALUES (?,?,?,?,?,?)",saldo,a,100,125,"Primero",dia.atTime(7,0));
        jdbc.update("INSERT INTO ajuste_saldo_inicial(saldo_inicial_usuario_idsaldo,usuario_responsable_id,monto_anterior,monto_nuevo,motivo,fecha_ajuste) VALUES (?,?,?,?,?,?)",saldo,a,125,150,"Segundo",dia.plusDays(1).atTime(8,0));
        var filas=historial.listar(a,dia,corte,50,0);
        assertEquals(12,filas.size());
        assertEquals(7,filas.stream().filter(f->f.fuente()==Fuente.APORTE).count());
        assertTrue(filas.stream().filter(f->f.metaId()!=null).allMatch(f->f.metaId()==m));
        var ingreso=filas.stream().filter(f->f.fuente()==Fuente.INGRESO).findFirst().orElseThrow();
        monto("100",ingreso.monto()); assertEquals("Salario",ingreso.origenIngreso());
        var gasto=filas.stream().filter(f->f.fuente()==Fuente.GASTO).findFirst().orElseThrow();
        assertNull(gasto.hora()); assertEquals("Sin clasificar",gasto.categoria());
        var version=filas.stream().filter(f->f.fuente()==Fuente.PLAN).findFirst().orElseThrow();
        assertNull(version.monto()); monto("35",version.montoPeriodico()); assertEquals("pausado",version.estadoPlanActual());
        var reversion=filas.stream().filter(f->"reversion_aporte".equals(f.tipo())).findFirst().orElseThrow();
        assertEquals(Long.valueOf(normal),reversion.aporteOrigenId()); assertEquals("normal",reversion.tipoAporteOrigen());
        assertEquals(Long.valueOf(cuota),reversion.cuotaId());
        var configuracion=filas.stream().filter(f->f.fuente()==Fuente.SALDO_INICIAL).findFirst().orElseThrow();
        monto("100",configuracion.monto());
        var ajuste=filas.stream().filter(f->f.fuente()==Fuente.AJUSTE_SALDO_INICIAL).findFirst().orElseThrow();
        assertNull(ajuste.monto()); monto("100",ajuste.montoAnterior()); monto("125",ajuste.montoNuevo());
        assertEquals(Long.valueOf(a),ajuste.usuarioResponsableId());
        assertEquals("Primero",ajuste.motivo());
        assertEquals(2,historial.listar(b,dia,corte,50,0).size());
    }
    @Test void respetaCorteMicrosegundosYOrdenDeterminista() {
        long a=cuenta();
        for (String hora : new String[]{"12:00:00.000001","12:00:00","11:59:59.999999",null,"12:00:00"}) {
            jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",a,10,dia,hora);
        }
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso) VALUES (?,?,?)",a,10,dia.minusDays(1));
        var filas=historial.listar(a,dia,corte,50,0);
        assertEquals(4,filas.size());
        assertEquals(LocalTime.NOON,filas.get(0).hora());
        assertTrue(filas.get(0).id()>filas.get(1).id());
        assertEquals(LocalTime.of(11,59,59,999999000),filas.get(2).hora());
        assertNull(filas.get(3).hora());
        assertEquals(filas.subList(0,2),historial.listar(a,dia,corte,2,0));
        assertEquals(filas.subList(2,4),historial.listar(a,dia,corte,2,2));
        assertTrue(historial.listar(a,dia,corte,2,4).isEmpty());
    }
    @Test void rechazaLimitesInvalidos() {
        long a=cuenta();
        assertThrows(MovimientoException.class,()->historial.listar(a,dia.plusDays(1),corte,50,0));
        assertThrows(MovimientoException.class,()->historial.listar(a,dia,corte,51,0));
        assertThrows(MovimientoException.class,()->historial.listar(a,dia,corte,50,-1));
        assertThrows(MovimientoException.class,()->historial.listar(a,dia,corte.plusNanos(1),50,0));
    }
}
