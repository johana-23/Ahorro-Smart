package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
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
class NotificacionesRestMySqlIntegrationTests {
    private static final String RUTA = "/api/v1/notificaciones";
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired AuthSessionService sesiones;
    @Autowired NotificacionService notificaciones;
    @Autowired WebApplicationContext context;
    private MockMvc mvc;
    record Cuenta(long id, String token) {}
    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }
    private Cuenta cuenta() {
        String correo = "avisos-rest-"+UUID.randomUUID()+"@example.invalid";
        long id = registro.register(new RegisterRequest("Usuario Avisos", correo, "ClavePrueba123"));
        return new Cuenta(id, "Bearer "+sesiones.login(correo,"ClavePrueba123").accessToken());
    }
    @Test void listarContarYMarcarSoloPropias() throws Exception {
        var a=cuenta(); var b=cuenta();
        var aviso=notificaciones.registrarEvento(a.id(),"recordatorio","Aviso propio","recordatorio:1");
        notificaciones.registrarEvento(b.id(),"alerta","Aviso ajeno","alerta:1");
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(get(RUTA).header("Authorization",a.token()).param("estado","no_leida"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.usuarioId").value(a.id())).andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(aviso.id()));
        mvc.perform(get(RUTA+"/no-leidas").header("Authorization",a.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.noLeidas").value(1));
        mvc.perform(post(RUTA+"/"+aviso.id()+"/leida").header("Authorization",b.token())).andExpect(status().isNotFound());
        for (int i=0;i<2;i++) mvc.perform(post(RUTA+"/"+aviso.id()+"/leida").header("Authorization",a.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("leida"));
        mvc.perform(get(RUTA+"/no-leidas").header("Authorization",a.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.noLeidas").value(0));
        assertEquals(1L,notificaciones.contarNoLeidas(b.id()));
        mvc.perform(get(RUTA).header("Authorization",a.token()).param("tamano","51")).andExpect(status().isBadRequest());
        mvc.perform(get(RUTA).header("Authorization",a.token()).param("estado","otro")).andExpect(status().isBadRequest());
    }
    @Test void preferenciasAutenticadasValidasYSinModificarOtraCuenta() throws Exception {
        var a=cuenta(); var b=cuenta(); String ruta=RUTA+"/preferencias";
        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta).header("Authorization",a.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.configurada").value(false)).andExpect(jsonPath("$.habilitado").value(false));
        mvc.perform(put(ruta).header("Authorization",a.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"habilitado\":true,\"frecuencia\":\"semanal\",\"horaPreferida\":\"25:00\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(ruta).header("Authorization",a.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"habilitado\":true,\"frecuencia\":\"mensual\",\"horaPreferida\":\"07:30\"}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.usuarioId").value(a.id())).andExpect(jsonPath("$.configurada").value(true))
                .andExpect(jsonPath("$.habilitado").value(true)).andExpect(jsonPath("$.horaPreferida").value("07:30"));
        mvc.perform(get(ruta).header("Authorization",b.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.configurada").value(false));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM notificacion WHERE usuario_idusuario=?",Long.class,a.id()));
    }
}
