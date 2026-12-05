package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Únicamente sobre smart_ahorro_ia_test con el esquema completo. Fixtures revertidos al finalizar. */
@SpringBootTest
@Transactional
class DashboardMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired DashboardService dashboard;

    private long usuario(String nombre) {
        return registration.register(new RegisterRequest(nombre, "dashboard-"+UUID.randomUUID()+"@example.invalid", "ClavePrueba123"));
    }
    @Test void consultaRealAisladaYSinEscrituras() {
        assertEquals("smart_ahorro_ia_test", jdbc.queryForObject("SELECT DATABASE()", String.class), "No se permiten fixtures fuera de la base de pruebas");
        long id=usuario("Usuario Dashboard"), otro=usuario("Otro usuario");
        LocalDate hoy=LocalDate.now(ZoneId.of("America/Bogota")), corte=hoy.minusDays(10);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia) VALUES (?,?,?)",id,new BigDecimal("500000.00"),corte);
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales) VALUES (?,?,?)",id,2000000,1200000);
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)",id,300000,hoy,"Ingreso válido");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)",id,900000,corte.minusDays(1),"Anterior al corte");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)",id,999999,hoy.plusDays(1),"Futuro");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)",otro,999999,hoy,"De otro usuario");
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,tipo_gasto) VALUES (?,?,?,?)",id,100000,hoy,"fijo");
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_actual,monto_objetivo,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)",id,"Meta propia",250000,1000000,corte,6,"en_progreso");
        long meta=jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=?",Long.class,id);
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte) VALUES (?,?,?,?)",meta,100000,corte.plusDays(1).atStartOfDay(),"saldo_inicial");
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte) VALUES (?,?,?,?)",meta,200000,hoy.minusDays(1).atStartOfDay(),"normal");
        long aporte=jdbc.queryForObject("SELECT idaporte FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=? AND tipo_aporte='normal'",Long.class,meta);
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte,aporte_origen_idaporte) VALUES (?,?,?,?,?)",meta,50000,hoy.atStartOfDay(),"reversion_aporte",aporte);
        var respuesta=dashboard.obtenerDashboard(id);
        assertEquals("Usuario Dashboard", respuesta.getNombreUsuario());
        assertEquals(0,new BigDecimal("550000").compareTo(respuesta.getPerfil().getSaldoActual()));
        assertEquals(0,new BigDecimal("800000").compareTo(respuesta.getPerfil().getDineroBolsilloEstimado()));
        assertEquals(0,new BigDecimal("250000").compareTo(respuesta.getPerfil().getAhorroReservado()));
        assertEquals("floreciendo",respuesta.getPlanta().getEstadoPlanta());
        assertEquals(1,respuesta.getMetas().size());
        assertTrue(respuesta.getMovimientos().stream().noneMatch(m->"Futuro".equals(m.getDescripcion()) || "De otro usuario".equals(m.getDescripcion())));
        var vacio=dashboard.obtenerDashboard(otro);
        assertNull(vacio.getPerfil().getSaldoActual());
        assertEquals("sin_metas",vacio.getPlanta().getEstadoPlanta());
        assertEquals("indeterminado",vacio.getSemaforo().getColor());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM planta_ahorro WHERE usuario_idusuario IN (?,?)",Integer.class,id,otro));
    }
}
