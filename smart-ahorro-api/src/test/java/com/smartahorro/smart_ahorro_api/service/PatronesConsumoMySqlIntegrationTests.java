package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.dto.PatronesConsumoResponse.TipoOportunidad;
import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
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
class PatronesConsumoMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired PatronesConsumoService patrones;
    private final LocalDateTime ahora = LocalDateTime.of(2026, 12, 6, 12, 0);
    private final LocalDate hoy = ahora.toLocalDate();

    @BeforeEach void protegerBase() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private long cuenta() {
        return registration.register(new RegisterRequest("Usuario Patrones", UUID.randomUUID() + "@example.invalid", "ClavePrueba123"));
    }
    private long categoria() {
        return jdbc.queryForObject("SELECT MIN(idcategoria) FROM categoria", Long.class);
    }
    private void gasto(long id, Long cat, String monto, LocalDate fecha, String hora, String tipo) {
        jdbc.update("INSERT INTO gasto(usuario_idusuario,categoria_idcategoria,monto,fecha_gasto,hora_gasto,tipo_gasto) VALUES (?,?,?,?,?,?)",
                id, cat, new BigDecimal(monto), fecha, hora, tipo);
    }
    private void ingreso(long id, String monto, LocalDate fecha, String hora) {
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",
                id, new BigDecimal(monto), fecha, hora);
    }
    private void monto(String esperado, BigDecimal real) {
        assertNotNull(real);
        assertEquals(0, new BigDecimal(esperado).compareTo(real));
    }

    @Test void comparaVentanasEquivalentesYCategoriasSinMezclarUsuarios() {
        long a = cuenta(), b = cuenta(), cat = categoria();
        LocalDate inicio = hoy.minusDays(2), finAnterior = inicio.minusDays(1);
        gasto(a,cat,"40",inicio,"09:00:00","variable");
        gasto(a,cat,"60",hoy,"12:00:00","variable");
        gasto(a,null,"25",hoy,null,"fijo");
        gasto(a,cat,"999",hoy,"12:00:00.000001","variable");
        gasto(a,cat,"50",finAnterior,"12:00:00","variable");
        gasto(a,cat,"999",finAnterior,"12:00:00.000001","variable");
        gasto(a,cat,"999",finAnterior.minusDays(3),null,"variable");
        gasto(b,cat,"999",hoy,null,"variable");
        ingreso(a,"200",hoy,null);
        ingreso(a,"100",finAnterior,null);
        ingreso(b,"999",hoy,null);
        var r = patrones.analizar(a,inicio,hoy,ahora);
        assertEquals(3,r.diasPeriodo());
        monto("125",r.resumen().gastos()); monto("75",r.resumen().balance());
        assertEquals(2,r.categorias().size());
        var c = r.categorias().getFirst();
        assertEquals(cat,c.categoriaId().longValue());
        monto("100",c.total()); monto("50",c.promedioPorRegistro()); monto("80",c.porcentajeGastos());
        assertEquals(2,c.cantidad()); assertEquals(2,c.diasConGastosVariables());
        monto("50",c.totalAnterior()); monto("50",c.variacionMonto()); monto("100",c.variacionPorcentaje());
        assertNull(r.categorias().getLast().categoriaId());
        monto("25",r.categorias().getLast().total()); assertNull(r.categorias().getLast().variacionPorcentaje());
        var anterior = r.comparacion();
        assertEquals(inicio.minusDays(3),anterior.inicio()); assertEquals(finAnterior,anterior.fin());
        assertEquals(finAnterior.atTime(12,0),anterior.cortePeriodo());
        monto("50",anterior.gastos()); monto("150",anterior.porcentajeVariacionGastos());
        monto("100",anterior.porcentajeVariacionIngresos()); monto("25",anterior.variacionBalance());
        assertEquals(4,r.oportunidades().size());
        assertTrue(r.oportunidades().stream().anyMatch(o -> o.tipo() == TipoOportunidad.VARIABLE_REPETIDO));
        assertTrue(r.oportunidades().stream().anyMatch(o -> o.tipo() == TipoOportunidad.AUMENTO_CATEGORIA));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?",Long.class,a));
    }

    @Test void sinRegistrosNoInventaPorcentajesNiOportunidades() {
        long a = cuenta();
        var r = patrones.analizar(a,null,null,ahora);
        assertEquals(EstadoDatos.SIN_MOVIMIENTOS,r.resumen().estadoDatos());
        assertEquals(EstadoDatos.SIN_MOVIMIENTOS,r.comparacion().estadoDatos());
        assertTrue(r.categorias().isEmpty()); assertTrue(r.oportunidades().isEmpty());
        assertNull(r.comparacion().porcentajeVariacionGastos());
        assertNull(r.comparacion().porcentajeVariacionIngresos());
        gasto(a,categoria(),"10",hoy,null,"variable");
        var solo = patrones.analizar(a,null,null,ahora);
        monto("10",solo.comparacion().variacionGastos());
        assertNull(solo.comparacion().porcentajeVariacionGastos());
        assertNull(solo.categorias().getFirst().variacionPorcentaje());
        assertEquals(1,solo.oportunidades().size());
        assertEquals(TipoOportunidad.MAYOR_CONCENTRACION,solo.oportunidades().getFirst().tipo());
    }

    @Test void historicoIncluyeDiaCompletoYLimiteMysqlNoInventaAnterior() {
        long a = cuenta(), cat = categoria();
        LocalDate fin = hoy.minusDays(1);
        gasto(a,cat,"10",fin,"23:59:59.999999","variable");
        gasto(a,cat,"20",fin.minusDays(1),"23:59:59.999999","fijo");
        var r = patrones.analizar(a,fin,fin,ahora);
        monto("10",r.resumen().gastos()); monto("20",r.comparacion().gastos());
        monto("-50",r.comparacion().porcentajeVariacionGastos());
        var limite = patrones.analizar(a,LocalDate.of(1000,1,1),LocalDate.of(1000,1,1),ahora);
        assertNull(limite.comparacion());
    }
}
