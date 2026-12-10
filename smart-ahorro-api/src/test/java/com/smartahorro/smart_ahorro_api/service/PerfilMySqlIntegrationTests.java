package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.repository.PerfilRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import java.math.BigDecimal;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class PerfilMySqlIntegrationTests {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired AuthSessionService sessions;
    @Autowired PerfilRepository perfiles;
    @Autowired UserRepository usuarios;
    @Autowired EntityManager em;
    @Autowired DashboardService dashboard;
    private MockMvc mvc;
    private static final String RUTA = "/api/v1/perfil";

    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class),
                "No ejecutar pruebas con datos fuera de la base de pruebas");
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private record Cuenta(long id, String email, String token) {}
    private Cuenta cuenta() {
        String email = "perfil-" + UUID.randomUUID() + "@example.invalid";
        long id = registration.register(new RegisterRequest("Usuario Perfil", email, "ClavePrueba123"));
        return new Cuenta(id, email, sessions.login(email, "ClavePrueba123").accessToken());
    }
    private String bearer(Cuenta c) { return "Bearer " + c.token(); }

    @Test void requiereAutenticacion() throws Exception {
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test void consultaSinPerfilNoCreaRegistro() throws Exception {
        var c = cuenta();
        mvc.perform(get(RUTA).header("Authorization", bearer(c)))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.usuarioId").value(c.id()))
                .andExpect(jsonPath("$.email").value(c.email()))
                .andExpect(jsonPath("$.ingresosAproximados").isEmpty())
                .andExpect(jsonPath("$.saldoActual").isEmpty());
        assertTrue(perfiles.findByUsuarioId(c.id()).isEmpty());
    }

    @Test void creaActualizaAislaYConservaSaldoReal() throws Exception {
        var a = cuenta(); var b = cuenta();
        String passwordOriginal = usuarios.findById(a.id()).orElseThrow().getPassword();
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia) VALUES (?,?,?)",
                a.id(), new BigDecimal("550000.25"), java.time.LocalDate.now(java.time.ZoneId.of("America/Bogota")));
        mvc.perform(post(RUTA).header("Authorization", bearer(a)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Nombre actualizado\",\"ingresosAproximados\":\"2000000.10\",\"gastosMensuales\":\"1200000.05\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dineroBolsilloEstimado").value(800000.05))
                .andExpect(jsonPath("$.saldoActual").value(550000.25));
        Long idPerfil = perfiles.findByUsuarioId(a.id()).orElseThrow().getId();
        mvc.perform(post(RUTA).header("Authorization", bearer(a)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Segundo nombre\",\"ingresosAproximados\":0,\"gastosMensuales\":200.50}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dineroBolsilloEstimado").value(-200.50));
        em.flush(); em.clear();
        assertEquals(idPerfil, perfiles.findByUsuarioId(a.id()).orElseThrow().getId());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM perfil WHERE usuario_idusuario=?", Integer.class, a.id()));
        var usuario = usuarios.findById(a.id()).orElseThrow();
        assertEquals("Segundo nombre", usuario.getName());
        assertEquals(a.email(), usuario.getEmail());
        assertEquals(passwordOriginal, usuario.getPassword());
        var d = dashboard.obtenerDashboard(a.id());
        assertEquals("Segundo nombre", d.getNombreUsuario());
        assertEquals(0, new BigDecimal("-200.50").compareTo(d.getPerfil().getDineroBolsilloEstimado()));
        assertEquals(0, new BigDecimal("550000.25").compareTo(d.getPerfil().getSaldoActual()));
        mvc.perform(get(RUTA).header("Authorization", bearer(b)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.usuarioId").value(b.id()))
                .andExpect(jsonPath("$.nombreUsuario").value("Usuario Perfil"))
                .andExpect(jsonPath("$.ingresosAproximados").isEmpty())
                .andExpect(jsonPath("$.saldoActual").isEmpty());
        assertTrue(perfiles.findByUsuarioId(b.id()).isEmpty());
    }

    @Test void compromisosYCapacidadConservanSaldoEIdentidad() throws Exception {
        var a = cuenta(); var b = cuenta();
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia) VALUES (?,?,?)",
                a.id(), new BigDecimal("500.00"), java.time.LocalDate.now(java.time.ZoneId.of("America/Bogota")));
        String datos = "{\"nombre\":\"Usuario Perfil\",\"ingresosAproximados\":100,\"gastosMensuales\":80";
        mvc.perform(post(RUTA).header("Authorization", bearer(a)).contentType(MediaType.APPLICATION_JSON)
                .content(datos + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.capacidadAhorro.estado").value("INCOMPLETA"))
                .andExpect(jsonPath("$.capacidadAhorro.capacidadMensual").isEmpty());
        mvc.perform(post(RUTA).header("Authorization", bearer(a)).contentType(MediaType.APPLICATION_JSON)
                .content(datos + ",\"compromisosMensuales\":20.01}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.capacidadAhorro.estado").value("NEGATIVA"))
                .andExpect(jsonPath("$.capacidadAhorro.capacidadMensual").value(-0.01))
                .andExpect(jsonPath("$.saldoActual").value(500.00));
        mvc.perform(post(RUTA).header("Authorization", bearer(a)).contentType(MediaType.APPLICATION_JSON)
                .content(datos + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.compromisosMensuales").value(20.01));
        for (String invalido : new String[]{"-1", "0.001", "10000000000"}) {
            mvc.perform(post(RUTA).header("Authorization", bearer(a)).contentType(MediaType.APPLICATION_JSON)
                    .content(datos + ",\"compromisosMensuales\":" + invalido + "}"))
                    .andExpect(status().isBadRequest());
        }
        em.flush(); em.clear();
        assertEquals(new BigDecimal("20.01"), perfiles.findByUsuarioId(a.id()).orElseThrow().getCompromisosMensuales());
        mvc.perform(post(RUTA).header("Authorization", bearer(a)).contentType(MediaType.APPLICATION_JSON)
                .content(datos + ",\"compromisosMensuales\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.capacidadAhorro.capacidadMensual").value(20))
                .andExpect(jsonPath("$.capacidadAhorro.estado").value("POSITIVA"));
        mvc.perform(get(RUTA).header("Authorization", bearer(b)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.capacidadAhorro.estado").value("INCOMPLETA"));
        assertTrue(perfiles.findByUsuarioId(b.id()).isEmpty());
    }

    @Test void rechazaDatosInvalidosSinModificarUsuario() throws Exception {
        var a = cuenta();
        for (String payload : new String[]{
                "{}",
                "{\"nombre\":\"  \",\"ingresosAproximados\":0,\"gastosMensuales\":0}",
                "{\"nombre\":\"Nombre valido\",\"ingresosAproximados\":-1,\"gastosMensuales\":0}",
                "{\"nombre\":\"Nombre valido\",\"ingresosAproximados\":0.001,\"gastosMensuales\":0}",
                "{\"nombre\":\"Nombre valido\",\"ingresosAproximados\":10000000000,\"gastosMensuales\":0}"
        }) {
            mvc.perform(post(RUTA).header("Authorization", bearer(a)).contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isBadRequest());
        }
        assertTrue(perfiles.findByUsuarioId(a.id()).isEmpty());
        assertEquals("Usuario Perfil", usuarios.findById(a.id()).orElseThrow().getName());
    }
}
