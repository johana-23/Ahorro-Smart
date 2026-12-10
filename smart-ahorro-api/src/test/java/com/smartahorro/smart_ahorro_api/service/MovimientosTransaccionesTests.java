package com.smartahorro.smart_ahorro_api.service;
import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.SolicitudMovimientoRepository;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
class MovimientosTransaccionesTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired IngresoService ingresos;
    @Autowired GastoService gastos;
    @Autowired SaldoDisponibleService saldos;
    @MockitoSpyBean SolicitudMovimientoRepository solicitudes;
    private LocalDate dia;
    private Long categoria;
    @BeforeEach void base() {
        assertEquals("smart_ahorro_ia_rbac_test",jdbc.queryForObject("SELECT DATABASE()",String.class),"Solo BD de pruebas");
        dia=MovimientoFinancieroService.ahora().toLocalDate().minusDays(1);
        categoria=jdbc.queryForObject("SELECT idcategoria FROM categoria WHERE nombre_categoria='Otros'",Long.class);
    }
    private long cuenta() {
        long id=registro.register(new RegisterRequest("Usuario Transacciones","mov-tx-"+UUID.randomUUID()+"@example.invalid","ClavePrueba123"));
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,100,?,?)",id,dia,dia.atStartOfDay());
        return id;
    }
    private <T> List<T> simultaneas(Callable<T> op) throws Exception {
        var pool=Executors.newFixedThreadPool(2); var listos=new CountDownLatch(2); var inicio=new CountDownLatch(1);
        Callable<T> tarea=()->{listos.countDown(); if(!inicio.await(10,TimeUnit.SECONDS)) throw new IllegalStateException("Inicio agotado"); return op.call();};
        try {
            var a=pool.submit(tarea); var b=pool.submit(tarea);
            assertTrue(listos.await(10,TimeUnit.SECONDS)); inicio.countDown();
            return List.of(a.get(40,TimeUnit.SECONDS),b.get(40,TimeUnit.SECONDS));
        } finally {inicio.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(45,TimeUnit.SECONDS));}
    }
    private GastoRequest gasto(String clave){return new GastoRequest("80",dia,LocalTime.NOON,"Compra","variable",categoria,clave);}
    private long contar(String tabla,long id){return jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla+" WHERE usuario_idusuario=?",Long.class,id);}
    @Test void dosGastosSimultaneosSoloUnoTieneFondos() throws Exception {
        long id=cuenta();
        var resultados=simultaneas(()->{try{gastos.registrar(id,gasto(UUID.randomUUID().toString()));return 201;}catch(MovimientoException e){return e.status().value();}});
        assertEquals(List.of(201,409),resultados.stream().sorted().toList());
        assertEquals(1,contar("gasto",id)); assertEquals(1,contar("solicitud_movimiento",id));
        assertEquals(0,new BigDecimal("20").compareTo(saldos.calcular(id,MovimientoFinancieroService.ahora()).monto()));
    }
    @Test void mismoUuidConcurrenteNoDuplicaYEsIndependientePorUsuario() throws Exception {
        long a=cuenta(), b=cuenta(); var d=gasto(UUID.randomUUID().toString());
        var r=simultaneas(()->gastos.registrar(a,d));
        assertEquals(r.get(0).movimientoId(),r.get(1).movimientoId());
        assertNotEquals(r.get(0).solicitudRepetida(),r.get(1).solicitudRepetida());
        assertEquals(1,contar("gasto",a));
        assertFalse(gastos.registrar(b,d).solicitudRepetida());assertEquals(1,contar("gasto",b));
    }
    @Test void falloDePersistenciaIdempotenciaRevierteMovimiento() {
        long id=cuenta();
        doThrow(new IllegalStateException("Fallo simulado")).when(solicitudes).confirmar(eq(id),anyString(),eq("ingreso"),anyString(),anyLong(),any(LocalDateTime.class));
        var d=new IngresoRequest("50",dia,LocalTime.NOON,"Prueba","Salario",UUID.randomUUID().toString());
        assertThrows(RuntimeException.class,()->ingresos.registrar(id,d));
        assertEquals(0,contar("ingreso",id));assertEquals(0,contar("solicitud_movimiento",id));
        assertEquals(0,new BigDecimal("100").compareTo(saldos.calcular(id,MovimientoFinancieroService.ahora()).monto()));
    }
}
