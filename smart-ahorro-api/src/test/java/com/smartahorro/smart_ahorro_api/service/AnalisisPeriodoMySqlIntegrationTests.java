package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse.Estado;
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
class AnalisisPeriodoMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired AnalisisFinancieroService analisis;
    private final LocalDateTime ahora = LocalDateTime.of(2026, 12, 6, 12, 0);
    private final LocalDate hoy = ahora.toLocalDate();

    @BeforeEach void protegerBase() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private long cuenta() {
        return registration.register(new RegisterRequest("Usuario Analisis", UUID.randomUUID() + "@example.invalid", "ClavePrueba123"));
    }
    private void ingreso(long id, String monto, LocalDate fecha, String hora) {
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",
                id, new BigDecimal(monto), fecha, hora);
    }
    private void gasto(long id, String monto, LocalDate fecha, String hora, String tipo) {
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto) VALUES (?,?,?,?,?)",
                id, new BigDecimal(monto), fecha, hora, tipo);
    }
    private void monto(String esperado, BigDecimal real) {
        assertNotNull(real);
        assertEquals(0, new BigDecimal(esperado).compareTo(real));
    }
    @Test void periodoEfectivoAislaUsuariosYNoDuplicaSaldo() {
        long a = cuenta(), b = cuenta();
        ingreso(a,"100.25",hoy.minusDays(5),null);
        ingreso(a,"200.75",hoy,"12:00:00");
        ingreso(a,"999",hoy,"12:00:00.000001");
        ingreso(a,"999",hoy.plusDays(1),null);
        ingreso(a,"999",hoy.minusDays(6),null);
        ingreso(b,"999",hoy,null);
        gasto(a,"40.10",hoy.minusDays(5),"09:00:00","fijo");
        gasto(a,"60.15",hoy,null,"variable");
        gasto(a,"999",hoy,"13:00:00","variable");
        gasto(b,"999",hoy,null,"variable");
        var resultado = analisis.analizarPeriodo(a,null,null,ahora);
        assertEquals(a, resultado.usuarioId());
        assertEquals(hoy.withDayOfMonth(1), resultado.inicio());
        assertEquals(hoy, resultado.fin());
        assertEquals(ahora, resultado.cortePeriodo());
        assertTrue(resultado.incluyeDiaEnCurso());
        monto("301.00",resultado.ingresos()); monto("100.25",resultado.gastos());
        monto("200.75",resultado.balance()); monto("40.10",resultado.gastosFijos());
        monto("60.15",resultado.gastosVariables()); monto("60.0",resultado.porcentajeVariable());
        monto("100.25",resultado.gastosSinClasificar());
        assertEquals(2,resultado.cantidadIngresos()); assertEquals(2,resultado.cantidadGastos());
        assertEquals(2,resultado.cantidadGastosSinClasificar()); assertEquals(2,resultado.movimientosSinHora());
        assertEquals(EstadoDatos.CON_MOVIMIENTOS,resultado.estadoDatos());
        assertNull(resultado.contextoActual().saldoDisponible());
        assertEquals(Estado.INCOMPLETA,resultado.contextoActual().capacidadAhorro().estado());
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?", Long.class,a));
        var historico = analisis.analizarPeriodo(a,hoy.minusDays(5),hoy.minusDays(5),ahora);
        monto("100.25",historico.ingresos()); monto("40.10",historico.gastos());
        assertFalse(historico.incluyeDiaEnCurso()); assertEquals(ahora,historico.contextoActual().consultadoEn());
    }
    @Test void distingueAusenciaDeDatosCapacidadCeroYNegativa() {
        long a = cuenta();
        var vacio = analisis.analizarPeriodo(a,null,null,ahora);
        assertEquals(EstadoDatos.SIN_MOVIMIENTOS,vacio.estadoDatos()); monto("0",vacio.balance());
        assertNull(vacio.porcentajeVariable()); assertNull(vacio.contextoActual().capacidadAhorro().capacidadMensual());
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales,compromisos_mensuales) VALUES (?,?,?,?)",a,100,80,20);
        monto("0",analisis.analizarPeriodo(a,null,null,ahora).contextoActual().capacidadAhorro().capacidadMensual());
        // Otro usuario evita caché de primer nivel de JPA al comprobar una segunda estimación.
        long b = cuenta();
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales,compromisos_mensuales) VALUES (?,?,?,?)",b,100,80,21);
        ingreso(b,"10",hoy,null);
        var soloIngreso = analisis.analizarPeriodo(b,null,null,ahora);
        assertEquals(EstadoDatos.SOLO_INGRESOS,soloIngreso.estadoDatos());
        assertEquals(Estado.NEGATIVA,soloIngreso.contextoActual().capacidadAhorro().estado());
        monto("-1",soloIngreso.contextoActual().capacidadAhorro().capacidadMensual());
        gasto(a,"15",hoy,null,"fijo");
        var soloGasto = analisis.analizarPeriodo(a,null,null,ahora);
        assertEquals(EstadoDatos.SOLO_GASTOS,soloGasto.estadoDatos()); monto("-15",soloGasto.balance());
    }
    @Test void rechazaPeriodosInvalidos() {
        long a = cuenta();
        assertThrows(MovimientoException.class, () -> analisis.analizarPeriodo(a,null,hoy,ahora));
        assertThrows(MovimientoException.class, () -> analisis.analizarPeriodo(a,hoy,null,ahora));
        assertThrows(MovimientoException.class, () -> analisis.analizarPeriodo(a,hoy,hoy.minusDays(1),ahora));
        assertThrows(MovimientoException.class, () -> analisis.analizarPeriodo(a,hoy,hoy.plusDays(1),ahora));
    }
}
