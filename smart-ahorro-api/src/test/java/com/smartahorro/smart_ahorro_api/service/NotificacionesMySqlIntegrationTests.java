package com.smartahorro.smart_ahorro_api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import jakarta.persistence.EntityManager;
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
import org.springframework.web.server.ResponseStatusException;

/**
 * Evidencia con MySQL real (base smart_ahorro_ia_test, con notificacion.sql ya ejecutado):
 * progreso, meta alcanzada, no duplicados y aislamiento entre usuarios.
 * SUPUESTO: meta_ahorro acepta estado_meta = 'ACTIVA'; ajustar si la columna usa otros valores.
 */
@SpringBootTest
@Transactional
class NotificacionesMySqlIntegrationTests {

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired RegistrationService registration;
    @Autowired AuthSessionService sessions;
    @Autowired ProgresoMetaService progreso;
    @Autowired NotificacionService notificaciones;
    private MockMvc mvc;

    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_test", jdbc.queryForObject("SELECT DATABASE()", String.class),
                "No ejecutar pruebas con datos fuera de la base de pruebas");
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private record Cuenta(long id, String token) {}

    private Cuenta cuenta() {
        String email = "notif-" + UUID.randomUUID() + "@example.invalid";
        long id = registration.register(new RegisterRequest("Usuario Notif", email, "ClavePrueba123"));
        return new Cuenta(id, sessions.login(email, "ClavePrueba123").accessToken());
    }

    private long crearMeta(long usuarioId, String actual) {
        jdbc.update("INSERT INTO meta_ahorro(nombre_meta, monto_actual, monto_objetivo, fecha_inicio, plazo_meses, "
                        + "estado_meta, usuario_idusuario) VALUES (?,?,?,?,?,?,?)",
                "Viaje", new BigDecimal(actual), new BigDecimal("1000"),
                LocalDate.now(ZoneId.of("America/Bogota")).minusDays(30), 6, "ACTIVA", usuarioId);
        return jdbc.queryForObject("SELECT MAX(idmeta_ahorro) FROM meta_ahorro WHERE usuario_idusuario=?",
                Long.class, usuarioId);
    }

    private void fijarMonto(long metaId, String monto) {
        em.flush();
        jdbc.update("UPDATE meta_ahorro SET monto_actual=? WHERE idmeta_ahorro=?", new BigDecimal(monto), metaId);
        em.clear();
    }

    private int contar(long usuarioId, String tipo) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notificacion WHERE usuario_idusuario=? AND tipo=?",
                Integer.class, usuarioId, tipo);
    }

    @Test void progresoYMetaAlcanzadaSinDuplicados() {
        var a = cuenta();
        long metaId = crearMeta(a.id(), "500");
        MetaAhorro meta = em.find(MetaAhorro.class, metaId);

        assertTrue(progreso.evaluar(meta));
        assertFalse(progreso.evaluar(meta));   // mismo evento: no se duplica
        assertFalse(progreso.evaluar(meta));
        assertEquals(1, contar(a.id(), "PROGRESO"));

        fijarMonto(metaId, "1000");
        meta = em.find(MetaAhorro.class, metaId);
        assertTrue(progreso.evaluar(meta));
        assertFalse(progreso.evaluar(meta));
        assertEquals(1, contar(a.id(), "META_ALCANZADA"));

        var fila = jdbc.queryForMap("SELECT * FROM notificacion WHERE usuario_idusuario=? AND tipo='META_ALCANZADA'",
                a.id());
        assertEquals(0, new BigDecimal("1000").compareTo((BigDecimal) fila.get("monto_ahorrado")));
        assertEquals(30, ((Number) fila.get("dias_empleados")).intValue());
        assertEquals("A_TIEMPO", fila.get("estado_cumplimiento"));
    }

    @Test void cadaUsuarioVeSoloSusNotificaciones() throws Exception {
        var a = cuenta();
        var b = cuenta();
        progreso.evaluar(em.find(MetaAhorro.class, crearMeta(a.id(), "500")));

        mvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + a.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + b.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        Long idDeA = jdbc.queryForObject("SELECT MIN(idnotificacion) FROM notificacion WHERE usuario_idusuario=?",
                Long.class, a.id());
        assertThrows(ResponseStatusException.class, () -> notificaciones.marcarLeida(b.id(), idDeA));
    }
}
