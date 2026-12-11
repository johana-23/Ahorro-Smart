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
class AnalisisFinancieroRestMySqlIntegrationTests {
    private static final String RUTA = "/api/v1/analisis-financiero";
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
        String correo = "analisis-rest-" + UUID.randomUUID() + "@example.invalid";
        long id = registro.register(new RegisterRequest("Usuario Análisis", correo, "ClavePrueba123"));
        return new Cuenta(id, "Bearer " + sesiones.login(correo, "ClavePrueba123").accessToken());
    }

    private void movimientos(Cuenta c, String ingreso, String gasto) {
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)",
                c.id(), new BigDecimal(ingreso), DIA, "09:00:00");
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto) VALUES (?,?,?,?,?)",
                c.id(), new BigDecimal(gasto), DIA, "10:00:00", "variable");
    }

    private void verificarSinPersistencia(Cuenta c) {
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?", Long.class, c.id()));
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM solicitud_ia WHERE usuario_idusuario=?", Long.class, c.id()));
        assertEquals(0L, jdbc.queryForObject("""
                SELECT COUNT(*) FROM recomendacion_ia r JOIN analisis_financiero a
                ON a.idanalisis = r.analisis_financiero_idanalisis WHERE a.usuario_idusuario=?
                """, Long.class, c.id()));
    }

    @Test void consultaConsolidadaAisladaPorJwtYSinPersistencia() throws Exception {
        var a = cuenta(); var b = cuenta();
        movimientos(a, "100.25", "40.10");
        movimientos(b, "900.00", "800.00");
        mvc.perform(get(RUTA).header("Authorization", a.token())
                .param("inicio", DIA.toString()).param("fin", DIA.toString())
                .param("usuarioId", Long.toString(b.id())))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.patrones.resumen.usuarioId").value(a.id()))
                .andExpect(jsonPath("$.patrones.resumen.ingresos").value(100.25))
                .andExpect(jsonPath("$.patrones.resumen.gastos").value(40.10))
                .andExpect(jsonPath("$.patrones.resumen.balance").value(60.15))
                .andExpect(jsonPath("$.patrones.resumen.estadoDatos").value("CON_MOVIMIENTOS"))
                .andExpect(jsonPath("$.patrones.resumen.contextoActual.capacidadAhorro.estado").value("INCOMPLETA"))
                .andExpect(jsonPath("$.patrones.categorias[0].nombre").value("Sin clasificar"))
                .andExpect(jsonPath("$.patrones.comparacion.inicio").value(DIA.minusDays(1).toString()))
                .andExpect(jsonPath("$.recomendaciones.fuente").value("REGLAS_INTERNAS"))
                .andExpect(jsonPath("$.recomendaciones.recomendaciones").isNotEmpty())
                .andExpect(jsonPath("$.datosSuficientesIa").value(true));
        mvc.perform(get(RUTA).header("Authorization", b.token())
                .param("inicio", DIA.toString()).param("fin", DIA.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patrones.resumen.usuarioId").value(b.id()))
                .andExpect(jsonPath("$.patrones.resumen.ingresos").value(900.0))
                .andExpect(jsonPath("$.patrones.resumen.gastos").value(800.0));
        verificarSinPersistencia(a); verificarSinPersistencia(b);
    }

    @Test void consultaPredeterminadaSinDatos() throws Exception {
        var c = cuenta();
        LocalDate hoy = LocalDate.now(ZoneId.of("America/Bogota"));
        mvc.perform(get(RUTA).header("Authorization", c.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patrones.resumen.inicio").value(hoy.withDayOfMonth(1).toString()))
                .andExpect(jsonPath("$.patrones.resumen.fin").value(hoy.toString()))
                .andExpect(jsonPath("$.patrones.resumen.estadoDatos").value("SIN_MOVIMIENTOS"))
                .andExpect(jsonPath("$.datosSuficientesIa").value(false));
        verificarSinPersistencia(c);
    }

    @Test void rechazaSolicitudesSinAutenticacionYMetodosDeEscritura() throws Exception {
        var c = cuenta();
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(get(RUTA).header("Authorization", "Bearer invalido")).andExpect(status().isUnauthorized());
        // RBAC deniega metodos no inventariados antes de llegar al controlador.
        mvc.perform(post(RUTA).header("Authorization", c.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"))
                .andExpect(header().string("Cache-Control", "no-store"));
        verificarSinPersistencia(c);
    }

    @Test void rechazaPeriodosInvalidos() throws Exception {
        var c = cuenta();
        String[][] invalidos = {{"2026-02-30", "2026-03-01"}, {"", "2026-01-15"},
                {"2026-01-16", "2026-01-15"}, {"2026-01-01", "9999-12-31"},
                {"999-01-01", "2026-01-15"}, {"2026-1-1", "2026-01-15"}};
        for (String[] p : invalidos) {
            mvc.perform(get(RUTA).header("Authorization", c.token()).param("inicio", p[0]).param("fin", p[1]))
                    .andExpect(status().isBadRequest()).andExpect(header().string("Cache-Control", "no-store"));
        }
        mvc.perform(get(RUTA).header("Authorization", c.token()).param("inicio", DIA.toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(get(RUTA).header("Authorization", c.token()).param("fin", DIA.toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(get(RUTA).header("Authorization", c.token())
                .param("inicio", DIA.toString(), DIA.minusDays(1).toString()).param("fin", DIA.toString()))
                .andExpect(status().isBadRequest());
        verificarSinPersistencia(c);
    }
}
