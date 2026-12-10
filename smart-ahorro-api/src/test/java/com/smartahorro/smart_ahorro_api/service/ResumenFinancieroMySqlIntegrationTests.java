package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ResumenFinancieroMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired ResumenFinancieroService resumen;
    @Autowired ObjectMapper json;
    private final LocalDate dia = LocalDate.of(2026, 1, 15);

    @BeforeEach void protegerBase() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private long cuenta() {
        return registration.register(new RegisterRequest("NombrePrivadoPrueba", UUID.randomUUID() + "@example.invalid", "ClavePrueba123"));
    }
    private void movimientos(long id, String ingreso, String gasto, Long categoria) {
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",
                id, new BigDecimal(ingreso), dia, "09:00:00");
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto,categoria_idcategoria) VALUES (?,?,?,?,?,?)",
                id, new BigDecimal(gasto), dia, "10:00:00", "variable", categoria);
    }
    private long cantidad(long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?", Long.class, id);
    }
    private BigDecimal capacidad(long id) {
        return jdbc.queryForObject("SELECT capacidad_ahorro FROM analisis_financiero WHERE idanalisis=?", BigDecimal.class, id);
    }
    @Test void consultaNoPersisteYReservaGuardaSoloIndicadoresDelUsuario() {
        long a = cuenta(), b = cuenta();
        String textoPrivado = "TextoPrivadoCategoria";
        jdbc.update("INSERT INTO categoria(nombre_categoria) VALUES (?)", textoPrivado);
        Long categoria = jdbc.queryForObject("SELECT idcategoria FROM categoria WHERE nombre_categoria=?", Long.class, textoPrivado);
        movimientos(a,"100.25","40.10",categoria);
        movimientos(b,"900","800",null);
        var local = resumen.consultar(a,dia,dia);
        assertTrue(local.datosSuficientesIa());
        assertFalse(local.recomendaciones().recomendaciones().isEmpty());
        assertEquals(0,cantidad(a));
        var preparado = resumen.registrarParaIa(a,dia,dia);
        var r = preparado.resumenIa();
        assertEquals(0,new BigDecimal("100.25").compareTo(r.ingresos()));
        assertEquals(0,new BigDecimal("40.10").compareTo(r.gastos()));
        assertEquals(0,new BigDecimal("60.15").compareTo(r.balance()));
        assertNull(r.contextoActual().capacidadMensualEstimada());
        assertNull(capacidad(preparado.analisisId()));
        assertEquals(1,cantidad(a)); assertEquals(0,cantidad(b));
        assertEquals(a,jdbc.queryForObject("SELECT usuario_idusuario FROM analisis_financiero WHERE idanalisis=?", Long.class, preparado.analisisId()).longValue());
        assertEquals(0,new BigDecimal("100.25").compareTo(jdbc.queryForObject("SELECT total_ingresos FROM analisis_financiero WHERE idanalisis=?",BigDecimal.class,preparado.analisisId())));
        assertEquals(0,new BigDecimal("40.10").compareTo(jdbc.queryForObject("SELECT total_gastos FROM analisis_financiero WHERE idanalisis=?",BigDecimal.class,preparado.analisisId())));
        String externo = json.writeValueAsString(r);
        for (String prohibido : new String[]{"usuarioId", "analisisId", "categoriaId", "nombre", "email", "password", textoPrivado, "NombrePrivadoPrueba", "ClavePrueba123"}) {
            assertFalse(externo.contains(prohibido), prohibido);
        }
        assertTrue(externo.contains("OTRA_CATEGORIA"));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM solicitud_ia WHERE usuario_idusuario=?",Long.class,a));
    }
    @Test void persisteCapacidadCeroYNegativaSinConfundirlasConNull() {
        long a = cuenta(), b = cuenta();
        movimientos(a,"100","50",null); movimientos(b,"100","50",null);
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales,compromisos_mensuales) VALUES (?,?,?,?)",a,100,80,20);
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales,compromisos_mensuales) VALUES (?,?,?,?)",b,100,80,21);
        assertEquals(0,BigDecimal.ZERO.compareTo(capacidad(resumen.registrarParaIa(a,dia,dia).analisisId())));
        assertEquals(0,new BigDecimal("-1").compareTo(capacidad(resumen.registrarParaIa(b,dia,dia).analisisId())));
    }
    @Test void rechazaAusenciaDeDatosSinGuardar() {
        long a = cuenta();
        assertFalse(resumen.consultar(a,dia,dia).datosSuficientesIa());
        var error = assertThrows(MovimientoException.class, () -> resumen.registrarParaIa(a,dia,dia));
        assertEquals("DATOS_INSUFICIENTES_IA",error.codigo());
        assertEquals(0,cantidad(a));
    }
    @Test void rechazaDesbordamientoDeMontosSinRedondear() {
        long a = cuenta();
        movimientos(a,"9999999999.99","1",null);
        movimientos(a,"1","1",null);
        assertEquals(0,new BigDecimal("10000000000.99").compareTo(resumen.consultar(a,dia,dia).patrones().resumen().ingresos()));
        var error = assertThrows(MovimientoException.class, () -> resumen.registrarParaIa(a,dia,dia));
        assertEquals("ANALISIS_FUERA_RANGO",error.codigo());
        assertEquals(0,cantidad(a));
    }
}
