package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.dto.ReporteResponse;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
class ReporteFinancieroMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired ReporteFinancieroService reportes;
    private final LocalDateTime ahora = LocalDateTime.of(2026, 12, 7, 12, 0);
    private final LocalDate hoy = ahora.toLocalDate();

    @BeforeEach void protegerBase() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private long cuenta() {
        return registration.register(new RegisterRequest("Usuario Reporte", UUID.randomUUID() + "@example.invalid", "ClavePrueba123"));
    }
    private void ingreso(long id, String monto, LocalDate fecha, String hora) {
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",
                id, new BigDecimal(monto), fecha, hora);
    }
    private void gasto(long id, String monto, LocalDate fecha, String hora, String tipo, Long categoria) {
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto,categoria_idcategoria) VALUES (?,?,?,?,?,?)",
                id, new BigDecimal(monto), fecha, hora, tipo, categoria);
    }
    private void monto(String esperado, BigDecimal real) {
        assertNotNull(real); assertEquals(0, new BigDecimal(esperado).compareTo(real));
    }
    @Test void seisMesesMismoCorteYPropietario() {
        long a = cuenta(), b = cuenta();
        Long categoria = jdbc.queryForObject("SELECT MIN(idcategoria) FROM categoria", Long.class);
        assertNotNull(categoria, "Se requiere el catálogo inicial del SQL consolidado");
        ingreso(a,"999",LocalDate.of(2026,6,30),null);
        ingreso(a,"100.25",LocalDate.of(2026,7,1),null);
        ingreso(a,"200.75",hoy,"12:00:00");
        ingreso(a,"999",hoy,"12:00:00.000001");
        ingreso(b,"999",hoy,null);
        gasto(a,"40.10",LocalDate.of(2026,7,1),"09:00:00","fijo",categoria);
        gasto(a,"60.15",hoy,null,"variable",null);
        gasto(a,"999",LocalDate.of(2026,6,30),null,"variable",categoria);
        gasto(a,"999",hoy,"13:00:00","variable",categoria);
        gasto(b,"999",hoy,null,"variable",categoria);
        var r = reportes.consultar(a,null,null,ahora);
        assertEquals(a,r.resumen().usuarioId());
        assertEquals(LocalDate.of(2026,7,1),r.resumen().inicio());
        assertEquals(ahora,r.resumen().cortePeriodo());
        assertEquals(List.of("2026-07","2026-08","2026-09","2026-10","2026-11","2026-12"),
                r.meses().stream().map(ReporteResponse.Mes::mes).toList());
        monto("301.00",r.resumen().ingresos()); monto("100.25",r.resumen().gastos());
        monto("200.75",r.resumen().balance()); monto("40.10",r.resumen().gastosFijos());
        monto("60.15",r.resumen().gastosVariables());
        monto("100.25",r.meses().getFirst().ingresos()); monto("0",r.meses().get(1).gastos());
        monto("200.75",r.meses().getLast().ingresos());
        assertFalse(r.meses().getFirst().parcial()); assertTrue(r.meses().getLast().parcial());
        assertEquals(ahora,r.meses().getLast().corte());
        assertEquals(2,r.categorias().size());
        assertNull(r.categorias().getFirst().categoriaId());
        monto("60.0",r.categorias().getFirst().porcentaje());
        assertEquals(categoria,r.categorias().getLast().categoriaId());
        assertEquals(0,r.resumen().gastos().compareTo(r.categorias().stream().map(ReporteResponse.Categoria::monto).reduce(BigDecimal.ZERO,BigDecimal::add)));
        assertEquals(0,r.resumen().ingresos().compareTo(r.meses().stream().map(ReporteResponse.Mes::ingresos).reduce(BigDecimal.ZERO,BigDecimal::add)));
        assertEquals(0,r.resumen().gastos().compareTo(r.meses().stream().map(ReporteResponse.Mes::gastos).reduce(BigDecimal.ZERO,BigDecimal::add)));
        assertEquals(r.resumen().cantidadGastos(),r.meses().stream().mapToLong(ReporteResponse.Mes::cantidadGastos).sum());
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?",Long.class,a));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM solicitud_ia WHERE usuario_idusuario=?",Long.class,a));
    }
    @Test void personalizadoRecortaMesesYConservaContextoActual() {
        long a = cuenta();
        LocalDate inicio=LocalDate.of(2026,10,15), fin=LocalDate.of(2026,11,10);
        ingreso(a,"999",inicio.minusDays(1),null);
        ingreso(a,"80",inicio,"10:00:00");
        gasto(a,"20",fin,"23:59:59.999999","variable",null);
        gasto(a,"999",fin.plusDays(1),null,"fijo",null);
        var r=reportes.consultar(a,inicio,fin,ahora);
        assertEquals(2,r.meses().size());
        assertEquals(inicio,r.meses().getFirst().inicio()); assertEquals(fin,r.meses().getLast().fin());
        assertTrue(r.meses().stream().allMatch(ReporteResponse.Mes::parcial));
        assertEquals(fin.atTime(23,59,59,999999000),r.resumen().cortePeriodo());
        assertFalse(r.resumen().incluyeDiaEnCurso());
        monto("60",r.resumen().balance()); monto("20",r.categorias().getFirst().monto());
        assertEquals(ahora,r.resumen().contextoActual().consultadoEn());
    }
    @Test void vacioYValidaciones() {
        long a=cuenta();
        var r=reportes.consultar(a,null,null,ahora);
        assertEquals(EstadoDatos.SIN_MOVIMIENTOS,r.resumen().estadoDatos());
        assertTrue(r.categorias().isEmpty()); assertNull(r.resumen().porcentajeVariable());
        assertTrue(r.meses().stream().allMatch(m -> m.ingresos().signum()==0 && m.gastos().signum()==0));
        assertThrows(MovimientoException.class,()->reportes.consultar(a,null,hoy,ahora));
        assertThrows(MovimientoException.class,()->reportes.consultar(a,hoy,hoy.minusDays(1),ahora));
        assertThrows(MovimientoException.class,()->reportes.consultar(a,hoy,hoy.plusDays(1),ahora));
        assertThrows(MovimientoException.class,()->reportes.consultar(a,hoy.minusYears(10),hoy,ahora));
    }
}
