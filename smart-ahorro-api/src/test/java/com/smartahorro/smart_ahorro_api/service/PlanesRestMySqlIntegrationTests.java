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
class PlanesRestMySqlIntegrationTests {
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
        String correo = "plan-rest-"+UUID.randomUUID()+"@example.invalid";
        long u = registro.register(new RegisterRequest("Usuario Planes", correo, "ClavePrueba123"));
        perfiles.actualizar(u, new PerfilRequest("Usuario Planes", new BigDecimal("1000.00"), BigDecimal.ZERO, BigDecimal.ZERO));
        return new Cuenta(u, sesiones.login(correo,"ClavePrueba123").accessToken());
    }
    private String token(Cuenta c) { return "Bearer "+c.token(); }
    private long meta(Cuenta c) {
        return metas.registrar(c.id(), new MetaAhorroRequest("Meta REST", "300.00", 3, "0", UUID.randomUUID().toString())).movimientoId();
    }
    @Test void propuestaSinEscrituraConfirmacionReintentoYConsultaAutorizada() throws Exception {
        var c=cuenta(); var ajena=cuenta(); long m=meta(c); String ruta="/api/v1/metas/"+m+"/planes";
        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta).header("Authorization", token(ajena))).andExpect(status().isNotFound());
        mvc.perform(get(ruta).header("Authorization", token(c))).andExpect(status().isOk()).andExpect(jsonPath("$.planes.length()").value(0));
        mvc.perform(post(ruta+"/propuesta").header("Authorization",token(c)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"frecuencia\":\"mensual\"}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.evaluacion.elegido.aporteEvaluado").value(100.0));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=?",Long.class,m));
        String cuerpo="""
                {"frecuencia":"mensual","montoAporte":"100.00","aceptaAdvertencias":false,"claveIdempotencia":"%s"}
                """.formatted(UUID.randomUUID());
        mvc.perform(post(ruta).header("Authorization",token(c)).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.tipo").value("plan"));
        mvc.perform(post(ruta).header("Authorization",token(c)).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk()).andExpect(jsonPath("$.solicitudRepetida").value(true));
        long id=jdbc.queryForObject("SELECT idplan FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=?",Long.class,m);
        String p="/api/v1/planes/"+id;
        mvc.perform(get(p+"/aportes-programados").header("Authorization",token(ajena))).andExpect(status().isNotFound());
        mvc.perform(get(p+"/aportes-programados").header("Authorization",token(c))).andExpect(status().isOk()).andExpect(jsonPath("$.cuotas.length()").value(3));
        mvc.perform(post(p+"/pausa").header("Authorization",token(ajena))).andExpect(status().isNotFound());
        mvc.perform(post(p+"/pausa").header("Authorization",token(c))).andExpect(status().isOk()).andExpect(jsonPath("$.plan.estado").value("pausado"));
        mvc.perform(post(p+"/finalizacion").header("Authorization",token(c))).andExpect(status().isConflict());
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?",Long.class,m));
    }
    @Test void rechazaPropuestaInvalidaYConfirmacionSinAdvertencias() throws Exception {
        var c=cuenta(); long m=meta(c); String ruta="/api/v1/metas/"+m+"/planes";
        for (String cuerpo : new String[]{"{\"frecuencia\":\"diaria\"}","{\"frecuencia\":\"mensual\",\"montoAporte\":\"0\"}"}) {
            mvc.perform(post(ruta+"/propuesta").header("Authorization",token(c)).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isBadRequest());
        }
        String cuerpo="""
                {"frecuencia":"mensual","montoAporte":"1.00","aceptaAdvertencias":false,"claveIdempotencia":"%s"}
                """.formatted(UUID.randomUUID());
        mvc.perform(post(ruta).header("Authorization",token(c)).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("PLAN_REQUIERE_CONFIRMACION"));
    }
}
