package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.PerfilRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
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

@SpringBootTest
class SimulacionRestMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired AuthSessionService sesiones;
    @Autowired MetaAhorroService metas;
    @Autowired PerfilService perfiles;
    @Autowired WebApplicationContext context;
    private MockMvc mvc;
    record Cuenta(long id, String token) {}
    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }
    private Cuenta cuenta() {
        String correo = "sim-rest-"+UUID.randomUUID()+"@example.invalid";
        long u = registro.register(new RegisterRequest("Usuario Planes", correo, "ClavePrueba123"));
        perfiles.actualizar(u, new PerfilRequest("Usuario Planes", new BigDecimal("1000.00"), BigDecimal.ZERO, BigDecimal.ZERO));
        return new Cuenta(u, sesiones.login(correo,"ClavePrueba123").accessToken());
    }
    private String token(Cuenta c) { return "Bearer "+c.token(); }
    private long meta(Cuenta c) {
        return metas.registrar(c.id(), new MetaAhorroRequest("Meta REST", "300.00", 3, "0", UUID.randomUUID().toString())).movimientoId();
    }
    @Test void consultaYComparacionNoModificanLaMetaNiLosPlanes() throws Exception {
        var c=cuenta(); long m=meta(c); String ruta="/api/v1/metas/"+m+"/simulacion";
        var antes=jdbc.queryForMap("SELECT * FROM meta_ahorro WHERE idmeta_ahorro=?",m);
        mvc.perform(get(ruta).header("Authorization",token(c))).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.metaId").value(m))
                .andExpect(jsonPath("$.alternativas.length()").value(0));
        mvc.perform(post(ruta).header("Authorization",token(c)).contentType(MediaType.APPLICATION_JSON).content("""
                {"escenarios":[{"montoObjetivo":"450.00","plazoMeses":6,"frecuencia":"mensual","montoAporte":"75.00"},
                {"frecuencia":"quincenal","montoAporte":"0"}]}
                """)).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.alternativas.length()").value(2))
                .andExpect(jsonPath("$.alternativas[0].proyeccion.montoObjetivo").value(450.0))
                .andExpect(jsonPath("$.alternativas[1].proyeccion.estado").value("SIN_APORTE"));
        assertEquals(antes,jdbc.queryForMap("SELECT * FROM meta_ahorro WHERE idmeta_ahorro=?",m));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=?",Long.class,m));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?",Long.class,m));
    }
    @Test void protegeAutenticacionPropiedadYValidacion() throws Exception {
        var c=cuenta(); var ajena=cuenta(); long m=meta(c); String ruta="/api/v1/metas/"+m+"/simulacion";
        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta).header("Authorization",token(ajena))).andExpect(status().isNotFound());
        mvc.perform(post(ruta).header("Authorization",token(ajena)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"escenarios\":[]}")).andExpect(status().isNotFound());
        mvc.perform(post(ruta).header("Authorization",token(c)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"escenarios\":[{\"frecuencia\":\"mensual\",\"montoAporte\":\"-1\"}]}"))
                .andExpect(status().isBadRequest());
    }
}
