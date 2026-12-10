package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

/** Transacciones de servicio independientes; datos sintéticos únicamente en la BD de pruebas. */
@SpringBootTest
class MovimientosMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired AuthSessionService sesiones;
    @Autowired IngresoService ingresos;
    @Autowired GastoService gastos;
    @Autowired SaldoDisponibleService saldos;
    @Autowired DashboardService dashboard;
    @Autowired WebApplicationContext context;
    private MockMvc mvc;
    private LocalDate dia;
    private LocalTime horaCorte=LocalTime.of(10,0,0,123456000);
    private Long categoria;
    record Cuenta(long id,String token) {}
    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test",jdbc.queryForObject("SELECT DATABASE()",String.class),"No ejecutar fuera de la base de pruebas");
        mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        dia=MovimientoFinancieroService.ahora().toLocalDate().minusDays(1);
        categoria=jdbc.queryForObject("SELECT idcategoria FROM categoria WHERE nombre_categoria='Otros'",Long.class);
    }
    private Cuenta cuenta() {
        String email="mov-"+UUID.randomUUID()+"@example.invalid";
        long id=registro.register(new RegisterRequest("Usuario Movimientos",email,"ClavePrueba123"));
        return new Cuenta(id,sesiones.login(email,"ClavePrueba123").accessToken());
    }
    private String bearer(Cuenta c){return "Bearer "+c.token();}
    private void inicial(Cuenta c,String monto) {
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",c.id(),new BigDecimal(monto),dia,dia.atTime(horaCorte));
    }
    private IngresoRequest i(String monto,LocalTime hora,String clave){return new IngresoRequest(monto,dia,hora,"Ingreso prueba","Salario",clave);}
    private GastoRequest g(String monto,LocalTime hora,String clave){return new GastoRequest(monto,dia,hora,"Gasto prueba","variable",categoria,clave);}
    private String clave(){return UUID.randomUUID().toString();}
    private long cantidad(String tabla,Cuenta c) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla+" WHERE usuario_idusuario=?",Long.class,c.id());
    }
    private void saldo(Cuenta c,String esperado) {
        var real=saldos.calcular(c.id(),MovimientoFinancieroService.ahora()).monto();
        assertNotNull(real); assertEquals(0,new BigDecimal(esperado).compareTo(real));
    }
    @Test void ingresoSinSaldoGastoBloqueadoYRegistroIdempotente() {
        var c=cuenta(); var key=clave(); var datos=i("100.00",horaCorte,key);
        var a=ingresos.registrar(c.id(),datos);
        assertFalse(a.solicitudRepetida());
        assertTrue(ingresos.registrar(c.id(),i("100",horaCorte,key)).solicitudRepetida());
        assertEquals(1,cantidad("ingreso",c)); assertEquals(1,cantidad("solicitud_movimiento",c));
        assertEquals("IDEMPOTENCIA_CONFLICTO",assertThrows(MovimientoException.class,()->ingresos.registrar(c.id(),i("101",horaCorte,key))).codigo());
        assertEquals("SALDO_NO_CONFIGURADO",assertThrows(MovimientoException.class,()->gastos.registrar(c.id(),g("1",horaCorte,clave()))).codigo());
        inicial(c,"500"); saldo(c,"500");
        ingresos.eliminar(c.id(),a.movimientoId());
        assertTrue(ingresos.registrar(c.id(),datos).solicitudRepetida());
        assertEquals(0,cantidad("ingreso",c)); assertEquals(1,cantidad("solicitud_movimiento",c));
    }
    @Test void limiteExactoMicrosegundosYCrudGastos() {
        var c=cuenta(); inicial(c,"500");
        ingresos.registrar(c.id(),i("20",horaCorte.minusNanos(1000),clave()));
        ingresos.registrar(c.id(),i("30",horaCorte,clave()));
        var despues=horaCorte.plusNanos(1000);
        var a=ingresos.registrar(c.id(),i("100",despues,clave()));
        assertEquals(despues,ingresos.consultar(c.id(),a.movimientoId()).horaIngreso());
        assertEquals("10:00:00.123457",jdbc.queryForObject("SELECT CAST(hora_ingreso AS CHAR) FROM ingreso WHERE idingreso=?",String.class,a.movimientoId()));
        gastos.registrar(c.id(),g("900",horaCorte,clave())); saldo(c,"600");
        var b=gastos.registrar(c.id(),g("600",despues,clave())); saldo(c,"0");
        assertThrows(MovimientoException.class,()->gastos.registrar(c.id(),g("1",despues,clave())));
        assertThrows(MovimientoException.class,()->ingresos.eliminar(c.id(),a.movimientoId()));
        gastos.actualizar(c.id(),b.movimientoId(),g("500",despues,null)); saldo(c,"100");
        gastos.eliminar(c.id(),b.movimientoId()); saldo(c,"600");
        ingresos.actualizar(c.id(),a.movimientoId(),i("100",horaCorte,null)); saldo(c,"500");
    }
    @Test void correccionHistoricaYRecuperacionDeNegativo() {
        var c=cuenta(); inicial(c,"50");
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,tipo_gasto) VALUES (?,?,?,'variable')",c.id(),100,dia);
        long id=jdbc.queryForObject("SELECT idgasto FROM gasto WHERE usuario_idusuario=?",Long.class,c.id());
        assertNull(saldos.calcular(c.id(),MovimientoFinancieroService.ahora()).monto());
        assertThrows(MovimientoException.class,()->gastos.registrar(c.id(),g("1",horaCorte.plusHours(1),clave())));
        gastos.registrar(c.id(),g("500",horaCorte,clave()));
        gastos.actualizar(c.id(),id,new GastoRequest(null,null,horaCorte.plusHours(1),null,null,null,null));
        saldo(c,"-50"); assertNull(gastos.consultar(c.id(),id).categoriaId());
        assertThrows(MovimientoException.class,()->gastos.actualizar(c.id(),id,g("110",horaCorte.plusHours(1),null)));
        gastos.actualizar(c.id(),id,g("75",horaCorte.plusHours(1),null)); saldo(c,"-25");
        gastos.eliminar(c.id(),id); saldo(c,"50");
    }
    @Test void identidadPaginacionYEndpointsRest() throws Exception {
        var a=cuenta();var b=cuenta(); inicial(a,"100");
        mvc.perform(get("/api/v1/ingresos")).andExpect(status().isUnauthorized());
        int activas=jdbc.queryForObject("SELECT COUNT(*) FROM categoria WHERE activa=1",Integer.class);
        mvc.perform(get("/api/v1/categorias").header("Authorization",bearer(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(activas))
                .andExpect(jsonPath("$[*].nombreCategoria",org.hamcrest.Matchers.hasItem("Otros")));
        var key=clave(); String body="""
                {"monto":"25.25","fechaIngreso":"%s","horaIngreso":"11:00:00.123456","descripcion":"Prueba REST","origenIngreso":"Salario","claveIdempotencia":"%s"}
                """.formatted(dia,key);
        mvc.perform(post("/api/v1/ingresos").header("Authorization",bearer(a)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.usuarioId").value(a.id())).andExpect(jsonPath("$.confirmado").value(true));
        mvc.perform(post("/api/v1/ingresos").header("Authorization",bearer(a)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.solicitudRepetida").value(true));
        long id=jdbc.queryForObject("SELECT idingreso FROM ingreso WHERE usuario_idusuario=?",Long.class,a.id());
        String ruta="/api/v1/ingresos/"+id;
        mvc.perform(get(ruta).header("Authorization",bearer(b))).andExpect(status().isNotFound());
        mvc.perform(put(ruta).header("Authorization",bearer(b)).contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isNotFound());
        mvc.perform(delete(ruta).header("Authorization",bearer(b))).andExpect(status().isNotFound());
        mvc.perform(get(ruta).header("Authorization",bearer(a))).andExpect(status().isOk()).andExpect(jsonPath("$.monto").value("25.25"));
        mvc.perform(get("/api/v1/ingresos?page=0&size=10").header("Authorization",bearer(a))).andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(get("/api/v1/ingresos?page=-1&size=10").header("Authorization",bearer(a))).andExpect(status().isBadRequest());
        String putBody=body.replace(",\"claveIdempotencia\":\""+key+"\"", "").replace("25.25","40.25");
        mvc.perform(put(ruta).header("Authorization",bearer(a)).contentType(MediaType.APPLICATION_JSON).content(putBody)).andExpect(status().isOk()).andExpect(jsonPath("$.monto").value("40.25"));
        mvc.perform(delete(ruta).header("Authorization",bearer(a))).andExpect(status().isNoContent());
        assertEquals(0,cantidad("ingreso",a));
    }
    @Test void validacionesDeApiYGastoRest() throws Exception {
        var c=cuenta(); inicial(c,"200");
        String body="""
                {"monto":"25.25","fechaGasto":"%s","horaGasto":"11:00:00","descripcion":"Prueba gasto","tipoGasto":"fijo","categoriaId":%d,"claveIdempotencia":"%s"}
                """.formatted(dia,categoria,clave());
        for(String invalid: new String[]{body.replace("25.25","0"),body.replace("25.25","1.234"),body.replace(dia.toString(),dia.plusDays(10).toString()),body.replace("fijo","otro"),body.replace("\"categoriaId\":"+categoria,"\"categoriaId\":4294967295")})
            mvc.perform(post("/api/v1/gastos").header("Authorization",bearer(c)).contentType(MediaType.APPLICATION_JSON).content(invalid)).andExpect(status().isBadRequest());
        assertEquals(0,cantidad("gasto",c));
        mvc.perform(post("/api/v1/gastos").header("Authorization",bearer(c)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        long id=jdbc.queryForObject("SELECT idgasto FROM gasto WHERE usuario_idusuario=?",Long.class,c.id());
        mvc.perform(get("/api/v1/gastos/"+id).header("Authorization",bearer(c))).andExpect(status().isOk()).andExpect(jsonPath("$.categoriaNombre").value("Otros"));
        mvc.perform(get("/api/v1/gastos").header("Authorization",bearer(c))).andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));
        var otro=cuenta();
        mvc.perform(get("/api/v1/gastos/"+id).header("Authorization",bearer(otro))).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/gastos/"+id).header("Authorization",bearer(otro)).contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/gastos/"+id).header("Authorization",bearer(otro))).andExpect(status().isNotFound());
        String editado=body.replaceFirst(",\"claveIdempotencia\":\"[^\"]+\"", "").replace("25.25","50.25");
        mvc.perform(put("/api/v1/gastos/"+id).header("Authorization",bearer(c)).contentType(MediaType.APPLICATION_JSON).content(editado)).andExpect(status().isOk()).andExpect(jsonPath("$.monto").value("50.25"));
        saldo(c,"149.75");
        mvc.perform(post("/api/v1/gastos").header("Authorization",bearer(c)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.solicitudRepetida").value(true));
        saldo(c,"149.75");
        mvc.perform(delete("/api/v1/gastos/"+id).header("Authorization",bearer(c))).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/gastos").header("Authorization",bearer(c)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.solicitudRepetida").value(true));
        saldo(c,"200"); assertEquals(0,cantidad("gasto",c));
    }
    @Test void dashboardCombinaHorasYExcluyeFuturoDelMismoDia() {
        var c=cuenta(); var hoy=MovimientoFinancieroService.ahora().toLocalDate();
        inicial(c,"500");
        ingresos.registrar(c.id(),i("100",horaCorte.plusHours(1),clave()));
        gastos.registrar(c.id(),g("30",horaCorte.plusHours(2),clave()));
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso,descripcion) VALUES (?,?,?,?,'Futuro mismo día')",c.id(),999,hoy,"23:59:59.999999");
        var d=dashboard.obtenerDashboard(c.id());
        assertEquals("Gasto",d.getMovimientos().get(0).getTipo());
        assertEquals(horaCorte.plusHours(2),d.getMovimientos().get(0).getHora());
        assertTrue(d.getMovimientos().stream().noneMatch(m->"Futuro mismo día".equals(m.getDescripcion())));
        saldo(c,"570");
    }
}
