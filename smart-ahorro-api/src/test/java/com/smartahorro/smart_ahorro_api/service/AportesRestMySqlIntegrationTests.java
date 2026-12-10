package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class AportesRestMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired AuthSessionService sesiones;
    @Autowired MetaAhorroService metas;
    @Autowired WebApplicationContext context;
    private MockMvc mvc;
    record Cuenta(long id, String token) {}
    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }
    private String clave() { return UUID.randomUUID().toString(); }
    private Cuenta cuenta() {
        String correo = "aporte-rest-"+clave()+"@example.invalid";
        long u = registro.register(new RegisterRequest("Usuario Aportes REST", correo, "ClavePrueba123"));
        var corte = MovimientoFinancieroService.ahora().minusDays(1);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",
                u,new BigDecimal("200.00"),corte.toLocalDate(),corte);
        return new Cuenta(u, sesiones.login(correo,"ClavePrueba123").accessToken());
    }
    private long meta(Cuenta c) {
        return metas.registrar(c.id(), new MetaAhorroRequest("Meta REST", "100.00", 3, "20.00", clave())).movimientoId();
    }
    private String ruta(long m) { return "/api/v1/metas/"+m; }
    private ResultActions enviar(Cuenta c, String ruta, String datos) throws Exception {
        return mvc.perform(post(ruta).header("Authorization", "Bearer "+c.token()).contentType(MediaType.APPLICATION_JSON).content(datos));
    }
    private String monto(String monto, String k) { return "{\"monto\":\""+monto+"\",\"claveIdempotencia\":\""+k+"\"}"; }
    private String corregir(String monto) { return "{\"monto\":\""+monto+"\",\"motivo\":\"Corrección de prueba\",\"claveIdempotencia\":\""+clave()+"\"}"; }
    private long aporte(long m, String tipo) {
        return jdbc.queryForObject("SELECT idaporte FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=? AND tipo_aporte=? ORDER BY idaporte DESC LIMIT 1",Long.class,m,tipo);
    }
    @Test void consultaPropiedadValidacionEIdempotencia() throws Exception {
        var c=cuenta(); var otra=cuenta(); long m=meta(c); String ruta=ruta(m)+"/aportes";
        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta).header("Authorization","Bearer "+otra.token())).andExpect(status().isNotFound());
        enviar(otra,ruta,monto("10",clave())).andExpect(status().isNotFound());
        enviar(c,ruta,monto("0",clave())).andExpect(status().isBadRequest());
        String datos=monto("15.50",clave());
        enviar(c,ruta,datos).andExpect(status().isCreated()).andExpect(jsonPath("$.tipo").value("aporte"));
        enviar(c,ruta,datos).andExpect(status().isOk()).andExpect(jsonPath("$.solicitudRepetida").value(true));
        mvc.perform(get(ruta).header("Authorization","Bearer "+c.token())).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.reservaConciliada").value(true))
                .andExpect(jsonPath("$.ahorroInicial").value("20.00"))
                .andExpect(jsonPath("$.aportesNetos").value("15.50"))
                .andExpect(jsonPath("$.disponible").value("184.50"))
                .andExpect(jsonPath("$.contenido.length()").value(2));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=? AND tipo_aporte='normal'",Long.class,m));
    }
    @Test void cancelacionDevolucionCorreccionesYRutasAnidadas() throws Exception {
        var c=cuenta(); var otra=cuenta(); long m=meta(c), n=meta(c); String r=ruta(m);
        enviar(c,r+"/aportes",monto("30",clave())).andExpect(status().isCreated());
        long a=aporte(m,"normal");
        enviar(c,ruta(n)+"/aportes/"+a+"/reversion",corregir("5")).andExpect(status().isNotFound());
        enviar(otra,r+"/aportes/"+a+"/reversion",corregir("5")).andExpect(status().isNotFound());
        enviar(c,r+"/aportes/"+a+"/reversion",corregir("5")).andExpect(status().isCreated());
        String cancel="{\"devolverAportes\":false,\"claveIdempotencia\":\""+clave()+"\"}";
        enviar(c,r+"/cancelacion",cancel).andExpect(status().isOk()).andExpect(jsonPath("$.tipo").value("meta"));
        enviar(c,r+"/cancelacion",cancel).andExpect(status().isOk()).andExpect(jsonPath("$.solicitudRepetida").value(true));
        enviar(c,r+"/devoluciones","{\"motivo\":\"Recuperar fondos\",\"claveIdempotencia\":\""+clave()+"\"}").andExpect(status().isCreated());
        long d=aporte(m,"devolucion");
        enviar(c,r+"/aportes/"+d+"/compensacion",corregir("10")).andExpect(status().isCreated());
        enviar(c,r+"/ajustes-ahorro-inicial","{\"operacion\":\"aumento\",\"monto\":\"5\",\"motivo\":\"Ajustar declaración\",\"claveIdempotencia\":\""+clave()+"\"}").andExpect(status().isCreated());
        mvc.perform(get(r+"/aportes").header("Authorization","Bearer "+c.token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.ahorroInicial").value("25.00"))
                .andExpect(jsonPath("$.aportesNetos").value("10.00"))
                .andExpect(jsonPath("$.disponible").value("190.00"));
        assertEquals("cancelada",metas.consultar(c.id(),m).estadoMeta());
        assertEquals("35.00",metas.consultar(c.id(),m).montoActual());
    }
}
