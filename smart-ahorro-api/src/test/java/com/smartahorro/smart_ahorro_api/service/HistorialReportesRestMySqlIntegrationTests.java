package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class HistorialReportesRestMySqlIntegrationTests {
    private static final String HISTORIAL = "/api/v1/historial", REPORTES = "/api/v1/reportes";
    private static final LocalDate DIA = LocalDate.of(2026, 1, 15);
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired AuthSessionService sesiones;
    @Autowired WebApplicationContext context;
    private MockMvc mvc;
    record Cuenta(long id, String token) {}

    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private Cuenta cuenta() {
        String correo = "historial-rest-" + UUID.randomUUID() + "@example.invalid";
        long id = registro.register(new RegisterRequest("Usuario Reportes", correo, "ClavePrueba123"));
        return new Cuenta(id, "Bearer " + sesiones.login(correo, "ClavePrueba123").accessToken());
    }

    private void ingreso(Cuenta c, String monto) {
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",
                c.id(), new BigDecimal(monto), DIA, "09:00:00");
    }

    private void gasto(Cuenta c, String monto, Long categoria) {
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto,categoria_idcategoria) VALUES (?,?,?,?,?,?)",
                c.id(), new BigDecimal(monto), DIA, "10:00:00", "variable", categoria);
    }

    @Test void historialPaginadoConTotalesYFiltrosAislados() throws Exception {
        var a = cuenta(); var b = cuenta();
        Long cat = jdbc.queryForObject("SELECT MIN(idcategoria) FROM categoria", Long.class);
        assertNotNull(cat);
        ingreso(a, "100.25"); gasto(a, "40.10", null); gasto(a, "10.00", cat);
        ingreso(b, "900"); gasto(b, "800", cat);
        for (int pagina : new int[]{1, 2, 3}) {
            mvc.perform(get(HISTORIAL).header("Authorization", a.token())
                    .param("inicio", DIA.toString()).param("fin", DIA.toString())
                    .param("pagina", Integer.toString(pagina)).param("tamano", "1"))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(jsonPath("$.usuarioId").value(a.id()))
                    .andExpect(jsonPath("$.pagina").value(pagina))
                    .andExpect(jsonPath("$.totalRegistros").value(3))
                    .andExpect(jsonPath("$.totalPaginas").value(3))
                    .andExpect(jsonPath("$.totales.ingresos").value(100.25))
                    .andExpect(jsonPath("$.totales.gastos").value(50.10))
                    .andExpect(jsonPath("$.totales.balance").value(50.15))
                    .andExpect(jsonPath("$.registros.length()").value(1));
        }
        mvc.perform(get(HISTORIAL).header("Authorization", a.token())
                .param("inicio", DIA.toString()).param("fin", DIA.toString())
                .param("tipo", "GASTO").param("categoriaId", cat.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalRegistros").value(1))
                .andExpect(jsonPath("$.totales.gastos").value(10.0))
                .andExpect(jsonPath("$.registros[0].categoriaId").value(cat));
        mvc.perform(get(HISTORIAL).header("Authorization", a.token())
                .param("inicio", DIA.toString()).param("fin", DIA.toString()).param("sinClasificar", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalRegistros").value(1))
                .andExpect(jsonPath("$.totales.gastos").value(40.10));
        mvc.perform(get(HISTORIAL).header("Authorization", a.token())
                .param("inicio", DIA.toString()).param("fin", DIA.toString()).param("pagina", "4").param("tamano", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.registros").isEmpty())
                .andExpect(jsonPath("$.totalRegistros").value(3));
    }

    @Test void reporteConsolidadoAisladoYConsultasSinPersistencia() throws Exception {
        var a = cuenta(); var b = cuenta();
        ingreso(a, "100.25"); gasto(a, "40.10", null);
        ingreso(b, "900"); gasto(b, "800", null);
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_objetivo,monto_actual,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)",
                a.id(), "Meta propia", new BigDecimal("1000"), new BigDecimal("100"), DIA, 3, "en_progreso");
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_objetivo,monto_actual,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)",
                b.id(), "Meta ajena", new BigDecimal("1000"), new BigDecimal("900"), DIA, 3, "en_progreso");
        mvc.perform(get(REPORTES).header("Authorization", a.token())
                .param("inicio", DIA.toString()).param("fin", DIA.toString()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.resumen.usuarioId").value(a.id()))
                .andExpect(jsonPath("$.resumen.balance").value(60.15))
                .andExpect(jsonPath("$.meses.length()").value(1))
                .andExpect(jsonPath("$.meses[0].parcial").value(true))
                .andExpect(jsonPath("$.categorias[0].nombre").value("Sin clasificar"))
                .andExpect(jsonPath("$.ahorro.metas.length()").value(1))
                .andExpect(jsonPath("$.ahorro.metas[0].nombre").value("Meta propia"))
                .andExpect(jsonPath("$.ahorro.reservaActual.total").value(100.0));
        mvc.perform(get(HISTORIAL).header("Authorization", a.token())
                .param("inicio", DIA.toString()).param("fin", DIA.toString())).andExpect(status().isOk());
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?", Long.class, a.id()));
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM solicitud_ia WHERE usuario_idusuario=?", Long.class, a.id()));
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM ingreso WHERE usuario_idusuario=?", Long.class, a.id()));
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM gasto WHERE usuario_idusuario=?", Long.class, a.id()));
    }

    @Test void periodosPredeterminadosYResultadosVacios() throws Exception {
        var c = cuenta(); LocalDate hoy = LocalDate.now(ZoneId.of("America/Bogota"));
        mvc.perform(get(HISTORIAL).header("Authorization", c.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.inicio").value(hoy.withDayOfMonth(1).toString()))
                .andExpect(jsonPath("$.fin").value(hoy.toString())).andExpect(jsonPath("$.tamano").value(20))
                .andExpect(jsonPath("$.totalRegistros").value(0)).andExpect(jsonPath("$.totalPaginas").value(0));
        mvc.perform(get(REPORTES).header("Authorization", c.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.inicio").value(hoy.withDayOfMonth(1).minusMonths(5).toString()))
                .andExpect(jsonPath("$.resumen.fin").value(hoy.toString()))
                .andExpect(jsonPath("$.meses.length()").value(6)).andExpect(jsonPath("$.ahorro.metas").isEmpty());
    }

    @Test void autenticacionMetodosYParametrosInvalidos() throws Exception {
        var a = cuenta(); var b = cuenta();
        for (String ruta : new String[]{HISTORIAL, REPORTES}) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
            mvc.perform(get(ruta).header("Authorization", "Bearer invalido")).andExpect(status().isUnauthorized());
            // RBAC deniega metodos no inventariados antes de llegar al controlador.
            mvc.perform(post(ruta).header("Authorization", a.token()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.error").value("FORBIDDEN"))
                    .andExpect(header().string("Cache-Control", "no-store"));
            mvc.perform(get(ruta).header("Authorization", a.token()).param("usuarioId", Long.toString(b.id())))
                    .andExpect(status().isBadRequest());
            mvc.perform(get(ruta).header("Authorization", a.token()).param("inicio", DIA.toString()))
                    .andExpect(status().isBadRequest());
            mvc.perform(get(ruta).header("Authorization", a.token()).param("inicio", "2026-02-30").param("fin", "2026-03-01"))
                    .andExpect(status().isBadRequest()).andExpect(header().string("Cache-Control", "no-store"));
            mvc.perform(get(ruta).header("Authorization", a.token()).param("inicio", DIA.toString(), DIA.toString()).param("fin", DIA.toString()))
                    .andExpect(status().isBadRequest());
            mvc.perform(get(ruta).header("Authorization", a.token()).param("inicio", DIA.toString()).param("fin", "9999-12-31"))
                    .andExpect(status().isBadRequest());
        }
        String[][] invalidos = {{"pagina","0"},{"pagina","2147483648"},{"tamano","51"},{"tamano","1.5"},
                {"tipo","desconocido"},{"categoriaId","-1"},{"sinClasificar","1"},{"tipo",""}};
        for (String[] p : invalidos) {
            mvc.perform(get(HISTORIAL).header("Authorization", a.token()).param(p[0],p[1])).andExpect(status().isBadRequest());
        }
        mvc.perform(get(HISTORIAL).header("Authorization", a.token()).param("tipo","INGRESO").param("sinClasificar","true"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(HISTORIAL).header("Authorization", a.token()).param("categoriaId","1").param("sinClasificar","true"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(REPORTES).header("Authorization", a.token()).param("inicio","2000-01-01").param("fin",DIA.toString()))
                .andExpect(status().isBadRequest());
    }
    @Test void exportacionCompletaAcotadaYAutenticada() throws Exception {
        var a=cuenta(); var b=cuenta();
        for(int i=0;i<51;i++) ingreso(a,"1.25");
        ingreso(b,"999");
        mvc.perform(get(HISTORIAL+"/exportacion")).andExpect(status().isUnauthorized());
        mvc.perform(get(HISTORIAL+"/exportacion").header("Authorization",a.token())
                .param("inicio",DIA.toString()).param("fin",DIA.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.registros.length()").value(51))
                .andExpect(jsonPath("$.totales.ingresos").value(63.75));
        mvc.perform(get(REPORTES+"/exportacion").header("Authorization",a.token())
                .param("inicio",DIA.toString()).param("fin",DIA.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.historial.registros.length()").value(51))
                .andExpect(jsonPath("$.reporte.resumen.ingresos").value(63.75));
        mvc.perform(get(HISTORIAL+"/exportacion").header("Authorization",a.token()).param("pagina","1"))
                .andExpect(status().isBadRequest());
        for(int i=51;i<501;i++) ingreso(a,"1.25");
        mvc.perform(get(HISTORIAL+"/exportacion").header("Authorization",a.token())
                .param("inicio",DIA.toString()).param("fin",DIA.toString())).andExpect(status().isBadRequest());
    }
    @Test void multicriterioCompartePaginaTotalesGraficasYExportacion() throws Exception {
        var a=cuenta(); var b=cuenta();
        var cats=jdbc.queryForList("SELECT idcategoria FROM categoria ORDER BY idcategoria LIMIT 3",Long.class);
        assertEquals(3,cats.size());
        ingreso(a,"150"); ingreso(a,"200");
        jdbc.update("UPDATE ingreso SET origen_ingreso=IF(monto=150,'Salario','Otro'),descripcion='Común' WHERE usuario_idusuario=?",a.id());
        gasto(a,"20",cats.get(0)); gasto(a,"60",cats.get(1)); gasto(a,"100",cats.get(2)); gasto(a,"80",null);
        gasto(a,"70",cats.get(1));
        jdbc.update("UPDATE gasto SET tipo_gasto=IF(monto=70,'fijo','variable'),descripcion='Común' WHERE usuario_idusuario=?",a.id());
        gasto(b,"999",cats.get(1)); ingreso(b,"999");
        var q=new org.springframework.util.LinkedMultiValueMap<String,String>();
        q.add("inicio",DIA.toString());q.add("fin",DIA.toString());q.add("tipos","INGRESO,GASTO");
        q.add("categorias",cats.get(0)+","+cats.get(1));q.add("incluirSinClasificar","true");
        q.add("tiposGasto","variable");q.add("origen","Salario");q.add("montoMin","30.00");q.add("montoMax","180.00");
        q.add("buscar","Común");q.add("orden","monto_mayor");
        mvc.perform(get(HISTORIAL).header("Authorization",a.token()).params(q).param("tamano","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalRegistros").value(3))
                .andExpect(jsonPath("$.totales.ingresos").value(150)).andExpect(jsonPath("$.totales.gastos").value(140))
                .andExpect(jsonPath("$.registros[0].monto").value(150)).andExpect(jsonPath("$.filtros.tipos.length()").value(2));
        mvc.perform(get(HISTORIAL).header("Authorization",a.token()).params(q).param("tamano","1").param("pagina","2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.registros[0].monto").value(80));
        mvc.perform(get(REPORTES).header("Authorization",a.token()).params(q))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resumen.ingresos").value(150))
                .andExpect(jsonPath("$.resumen.gastos").value(140)).andExpect(jsonPath("$.resumen.balance").value(10))
                .andExpect(jsonPath("$.meses[0].gastos").value(140)).andExpect(jsonPath("$.categorias.length()").value(2))
                .andExpect(jsonPath("$.resumen.gastosVariables").value(140));
        mvc.perform(get(HISTORIAL+"/exportacion").header("Authorization",a.token()).params(q))
                .andExpect(status().isOk()).andExpect(jsonPath("$.registros.length()").value(3))
                .andExpect(jsonPath("$.totales.gastos").value(140));
        mvc.perform(get(REPORTES+"/exportacion").header("Authorization",a.token()).params(q))
                .andExpect(status().isOk()).andExpect(jsonPath("$.historial.registros.length()").value(3))
                .andExpect(jsonPath("$.historial.totales.gastos").value(140)).andExpect(jsonPath("$.reporte.resumen.gastos").value(140));
    }

    @Test void multicriterioRechazaListasMontosYParametrosInvalidos() throws Exception {
        var a=cuenta();
        for(String ruta:new String[]{HISTORIAL,REPORTES,HISTORIAL+"/exportacion",REPORTES+"/exportacion"}) {
            for(String[] p:new String[][]{{"tipos","GASTO,GASTO"},{"tipos","GASTO,AJENO"},{"categorias","1,-1"},
                    {"tiposGasto","otro"},{"metas","0"},{"estadosMeta","otro"},{"estadosPlan","otro"},
                    {"montoMin","1.001"},{"montoMax","10000000000"},{"orden","DROP TABLE"},{"incluirSinClasificar","1"}})
                mvc.perform(get(ruta).header("Authorization",a.token()).param(p[0],p[1])).andExpect(status().isBadRequest());
            mvc.perform(get(ruta).header("Authorization",a.token()).param("montoMin","100").param("montoMax","10"))
                    .andExpect(status().isBadRequest());
        }
    }

}
