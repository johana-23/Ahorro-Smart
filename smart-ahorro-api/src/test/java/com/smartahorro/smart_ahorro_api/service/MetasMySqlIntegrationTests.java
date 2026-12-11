package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Datos sintéticos; no ejecutar fuera del esquema de pruebas. */
@SpringBootTest
class MetasMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired AuthSessionService sesiones;
    @Autowired MetaAhorroService metas;
    @Autowired SaldoDisponibleService saldos;
    @Autowired WebApplicationContext context;
    private MockMvc mvc;
    record Cuenta(long id, String token) {}

    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }
    private Cuenta cuenta() {
        String email = "meta-" + UUID.randomUUID() + "@example.invalid";
        long id = registro.register(new RegisterRequest("Usuario Metas", email, "ClavePrueba123"));
        return new Cuenta(id, sesiones.login(email, "ClavePrueba123").accessToken());
    }
    private String clave() { return UUID.randomUUID().toString(); }
    private MetaAhorroRequest datos(String inicial, String key) {
        return new MetaAhorroRequest("Viaje", "100.00", 6, inicial, key);
    }
    private long cantidadMetas(long usuario) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM meta_ahorro WHERE usuario_idusuario=?", Long.class, usuario);
    }
    private long cantidadAportes(long meta) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?", Long.class, meta);
    }

    @Test void ahorroInicialNoConsumeDisponibleYReintentoNoDuplica() {
        var c = cuenta(); var key = clave();
        var corte = MovimientoFinancieroService.ahora().minusDays(1);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",
                c.id(), new BigDecimal("50.00"), corte.toLocalDate(), corte);
        var a = metas.registrar(c.id(), datos("25.50", key));
        assertFalse(a.solicitudRepetida());
        var b = metas.registrar(c.id(), datos("25.5", key));
        assertTrue(b.solicitudRepetida());
        assertEquals(a.movimientoId(), b.movimientoId());
        assertEquals(1L, cantidadMetas(c.id()));
        assertEquals(1L, cantidadAportes(a.movimientoId()));
        assertEquals("saldo_inicial", jdbc.queryForObject("SELECT tipo_aporte FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?", String.class, a.movimientoId()));
        assertEquals("25.50", metas.consultar(c.id(), a.movimientoId()).montoActual());
        assertEquals(0, new BigDecimal("50.00").compareTo(saldos.calcular(c.id(), MovimientoFinancieroService.ahora()).monto()));
        assertEquals("IDEMPOTENCIA_CONFLICTO", assertThrows(MovimientoException.class,
                () -> metas.registrar(c.id(), datos("26", key))).codigo());
    }

    @Test void ceroSinAporteYMetaCumplidaDesdeSuCreacion() {
        var c = cuenta();
        var cero = metas.registrar(c.id(), datos("0", clave()));
        assertEquals(0L, cantidadAportes(cero.movimientoId()));
        var completa = metas.registrar(c.id(), datos("100", clave()));
        assertEquals("cumplida", metas.consultar(c.id(), completa.movimientoId()).estadoMeta());
        assertEquals(1L, cantidadAportes(completa.movimientoId()));
        assertNull(saldos.calcular(c.id(), MovimientoFinancieroService.ahora()).monto());
    }

    @Test void validaMontosPlazoYEdicionSinAlterarHistorial() {
        var c = cuenta();
        for (String inicial : new String[]{"101", "-1", "1.001"})
            assertThrows(MovimientoException.class, () -> metas.registrar(c.id(), datos(inicial, clave())));
        assertThrows(MovimientoException.class, () -> metas.registrar(c.id(), new MetaAhorroRequest("Viaje", "100", 0, "0", clave())));
        assertEquals(0L, cantidadMetas(c.id()));
        long id = metas.registrar(c.id(), datos("25", clave())).movimientoId();
        assertThrows(MovimientoException.class, () -> metas.actualizar(c.id(), id, new MetaAhorroRequest("Viaje", "20", 6, null, null)));
        assertThrows(MovimientoException.class, () -> metas.actualizar(c.id(), id, new MetaAhorroRequest("Viaje", "100", 6, "0", null)));
        var antes = metas.consultar(c.id(), id);
        var despues = metas.actualizar(c.id(), id, new MetaAhorroRequest("Vacaciones", "120", 8, null, null));
        assertEquals(antes.fechaInicio(), despues.fechaInicio());
        assertEquals(antes.montoActual(), despues.montoActual());
        assertEquals("120.00", despues.montoObjetivo());
        assertEquals(1L, cantidadAportes(id));
    }

    @Test void planActivoProtegidoYPropiedadRest() throws Exception {
        var c = cuenta(); var ajeno = cuenta();
        String body = """
                {"nombreMeta":"Viaje","montoObjetivo":"100.00","plazoMeses":6,"montoInicial":"0","claveIdempotencia":"%s"}
                """.formatted(clave());
        mvc.perform(post("/api/v1/metas").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/metas").header("Authorization", "Bearer " + c.token()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.tipo").value("meta"));
        mvc.perform(post("/api/v1/metas").header("Authorization", "Bearer " + c.token()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.solicitudRepetida").value(true));
        long id = jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=?", Long.class, c.id());
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,estado_plan) VALUES (?,?,'mensual',?,'activo')",
                id, new BigDecimal("20.00"), MovimientoFinancieroService.ahora().toLocalDate());
        String cambio = """
                {"nombreMeta":"Viaje nuevo","montoObjetivo":"200","plazoMeses":6}
                """;
        mvc.perform(put("/api/v1/metas/"+id).header("Authorization", "Bearer " + ajeno.token()).contentType(MediaType.APPLICATION_JSON).content(cambio))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/metas/"+id).header("Authorization", "Bearer " + c.token()).contentType(MediaType.APPLICATION_JSON).content(cambio))
                .andExpect(status().isConflict());
        assertEquals("100.00", metas.consultar(c.id(), id).montoObjetivo());
    }
}
