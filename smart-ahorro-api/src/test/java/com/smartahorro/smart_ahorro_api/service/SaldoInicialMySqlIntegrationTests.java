package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;

@SpringBootTest
@Transactional
class SaldoInicialMySqlIntegrationTests {
    private static final String RUTA = "/api/v1/saldo-inicial";
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired AuthSessionService sesiones;
    @Autowired PerfilService perfiles;
    @Autowired DashboardService dashboard;
    @Autowired SaldoDisponibleService disponibles;
    private MockMvc mvc;

    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class),
                "No ejecutar pruebas fuera de la base de pruebas");
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }
    private record Cuenta(long id, String token) {}
    private Cuenta cuenta() {
        String email = "saldo-" + UUID.randomUUID() + "@example.invalid";
        long id = registro.register(new RegisterRequest("Usuario Saldo", email, "ClavePrueba123"));
        return new Cuenta(id, sesiones.login(email, "ClavePrueba123").accessToken());
    }
    private String bearer(Cuenta c) { return "Bearer " + c.token(); }
    private String ajuste(String monto, String motivo, String clave) {
        return "{\"montoNuevo\":" + monto + ",\"motivo\":\"" + motivo + "\",\"claveIdempotencia\":\"" + clave + "\"}";
    }
    private org.springframework.test.web.servlet.ResultActions enviar(Cuenta c, String ruta, String cuerpo) throws Exception {
        return mvc.perform(post(ruta).header("Authorization", bearer(c)).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }
    private void registrar(Cuenta c, String monto) throws Exception {
        enviar(c, RUTA, "{\"monto\":" + monto + "}").andExpect(status().isCreated());
    }
    private int cantidadAjustes(Cuenta c) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM ajuste_saldo_inicial a JOIN saldo_inicial_usuario s ON s.idsaldo=a.saldo_inicial_usuario_idsaldo WHERE s.usuario_idusuario=?", Integer.class, c.id());
    }
    private BigDecimal vigente(Cuenta c) {
        return jdbc.queryForObject("SELECT monto_inicial_vigente FROM saldo_inicial_usuario WHERE usuario_idusuario=?", BigDecimal.class, c.id());
    }
    private void importe(String esperado, BigDecimal real) { assertEquals(0, new BigDecimal(esperado).compareTo(real)); }

    @Test void protegeTodasLasOperaciones() throws Exception {
        for (String ruta : new String[]{RUTA, RUTA + "/ajustes"}) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
            mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        }
    }

    @Test void consultaAusenteNoEscribeYAdmiteCero() throws Exception {
        var a = cuenta();
        mvc.perform(get(RUTA).header("Authorization", bearer(a))).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.usuarioId").value(a.id())).andExpect(jsonPath("$.montoInicialVigente").isEmpty())
                .andExpect(jsonPath("$.fechaReferencia").isEmpty()).andExpect(jsonPath("$.fechaHoraReferencia").isEmpty())
                .andExpect(jsonPath("$.saldoActual").isEmpty());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM saldo_inicial_usuario WHERE usuario_idusuario=?", Integer.class, a.id()));
        enviar(a, RUTA, "{\"monto\":0}").andExpect(status().isCreated()).andExpect(jsonPath("$.saldoActual").value(0))
                .andExpect(jsonPath("$.fechaHoraReferencia").isString());
        assertEquals(LocalDate.now(ZoneId.of("America/Bogota")), jdbc.queryForObject(
                "SELECT fecha_referencia FROM saldo_inicial_usuario WHERE usuario_idusuario=?", LocalDate.class, a.id()));
        assertEquals(0, cantidadAjustes(a));
    }

    @Test void corteExactoDistingueMismoDiaYConservaReferenciaAlAjustar() throws Exception {
        var a = cuenta(); var b = cuenta();
        LocalDate dia = LocalDate.now(ZoneId.of("America/Bogota")).minusDays(1);
        LocalDateTime corte = dia.atTime(10,0,0,123456000);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)", a.id(), 300000, dia, corte);
        for (String hora : new String[]{"09:00:00", "10:00:00.123456", "10:00:00.123457"}) {
            jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso,descripcion) VALUES (?,?,?,?,?)", a.id(), 100000, dia, hora, "Ingreso prueba");
            jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto) VALUES (?,?,?,?,'fijo')", a.id(), 50000, dia, hora);
        }
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)", a.id(), 900000, dia.plusDays(2), "10:00:00");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)", b.id(), 900000, dia, "12:00:00");
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_actual,monto_objetivo,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)",a.id(),"Meta corte exacto",60000,100000,dia,6,"en_progreso");
        long meta = jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=?",Long.class,a.id());
        for (LocalDateTime momento : new LocalDateTime[]{corte.minusNanos(1000),corte,corte.plusNanos(1000)}) {
            jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte) VALUES (?,?,?,'normal')",meta,20000,momento);
        }
        mvc.perform(get(RUTA).header("Authorization", bearer(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoActual").value(330000))
                .andExpect(jsonPath("$.fechaHoraReferencia").value(corte.toString()));
        importe("330000", perfiles.consultar(a.id()).saldoActual());
        importe("330000", dashboard.obtenerDashboard(a.id()).getPerfil().getSaldoActual());
        enviar(a, RUTA + "/ajustes", ajuste("200000", "Corrección", UUID.randomUUID().toString())).andExpect(status().isOk());
        mvc.perform(get(RUTA).header("Authorization", bearer(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoActual").value(230000))
                .andExpect(jsonPath("$.fechaHoraReferencia").value(corte.toString()));
        assertEquals(corte, jdbc.queryForObject("SELECT fecha_hora_referencia FROM saldo_inicial_usuario WHERE usuario_idusuario=?",LocalDateTime.class,a.id()));
    }

    @Test void excluyeMovimientoFuturoDelMismoDiaYAdmiteHistoricoSinHoraDeDiaPosterior() {
        var a = cuenta();
        LocalDate dia = LocalDate.now(ZoneId.of("America/Bogota")).minusDays(2);
        var corte = dia.atTime(10,0);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)", a.id(), 300000, dia, corte);
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)", a.id(), 100000, dia, "11:00:00");
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto) VALUES (?,?,?,?,'fijo')", a.id(), 50000, dia, "13:00:00");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso) VALUES (?,?,?)", a.id(), 20000, dia.plusDays(1));
        importe("400000", disponibles.calcular(a.id(), dia.atTime(12,0)).monto());
        importe("350000", disponibles.calcular(a.id(), dia.atTime(14,0)).monto());
        importe("370000", disponibles.calcular(a.id(), dia.plusDays(1).atTime(14,0)).monto());
    }

    @Test void corteExactoSinHoraEnMovimientoDelCorteNoInventaSaldo() throws Exception {
        var a = cuenta();
        LocalDate dia = LocalDate.now(ZoneId.of("America/Bogota")).minusDays(1);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)", a.id(), 300000, dia, dia.atTime(10,0));
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,tipo_gasto) VALUES (?,?,?,'fijo')", a.id(), 50000, dia);
        mvc.perform(get(RUTA).header("Authorization", bearer(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.montoInicialVigente").value(300000)).andExpect(jsonPath("$.saldoActual").isEmpty());
        assertNull(perfiles.consultar(a.id()).saldoActual());
        assertNull(dashboard.obtenerDashboard(a.id()).getPerfil().getSaldoActual());
    }

    @Test void impideRegistroDuplicado() throws Exception {
        var a = cuenta(); registrar(a, "500000.25");
        enviar(a, RUTA, "{\"monto\":700000}").andExpect(status().isConflict());
        importe("500000.25", vigente(a));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM saldo_inicial_usuario WHERE usuario_idusuario=?", Integer.class, a.id()));
    }

    @Test void validaImportesYMotivo() throws Exception {
        var a = cuenta();
        for (String p : new String[]{"{}", "{\"monto\":-1}", "{\"monto\":0.001}", "{\"monto\":10000000000}"})
            enviar(a, RUTA, p).andExpect(status().isBadRequest());
        registrar(a, "9999999999.99");
        String clave = UUID.randomUUID().toString();
        for (String p : new String[]{ajuste("-1", "Motivo", clave), ajuste("0.001", "Motivo", clave),
                ajuste("10000000000", "Motivo", clave), ajuste("1", "  ", clave),
                ajuste("1", "a".repeat(256), clave), ajuste("1", "Motivo", "invalida")})
            enviar(a, RUTA + "/ajustes", p).andExpect(status().isBadRequest());
        importe("9999999999.99", vigente(a)); assertEquals(0, cantidadAjustes(a));
    }

    @Test void ajusteSinRegistroYConMismoMontoSeRechazan() throws Exception {
        var a = cuenta(); String clave = UUID.randomUUID().toString();
        enviar(a, RUTA + "/ajustes", ajuste("1", "Motivo", clave)).andExpect(status().isConflict());
        registrar(a, "100.00");
        enviar(a, RUTA + "/ajustes", ajuste("100", "Motivo", clave)).andExpect(status().isConflict());
        assertEquals(0, cantidadAjustes(a)); importe("100", vigente(a));
    }

    @Test void ajustesAuditablesSinCambiarCorteYSaldoNegativo() throws Exception {
        var a = cuenta();
        LocalDate hoy = LocalDate.now(ZoneId.of("America/Bogota"));
        LocalDate corte = hoy.minusDays(2);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia) VALUES (?,?,?)", a.id(), 500000, corte);
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)", a.id(), 900000, corte, "Incluido en corte");
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,tipo_gasto,descripcion) VALUES (?,?,?,'fijo',?)", a.id(), 400000, hoy, "Gasto válido");
        enviar(a, RUTA + "/ajustes", ajuste("600000.25", "Aumento", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ajuste.montoAnterior").value(500000))
                .andExpect(jsonPath("$.ajuste.montoNuevo").value(600000.25)).andExpect(jsonPath("$.ajuste.usuarioResponsableId").value(a.id()));
        enviar(a, RUTA + "/ajustes", ajuste("300000", "Disminución", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ajuste.montoAnterior").value(600000.25));
        mvc.perform(get(RUTA).header("Authorization", bearer(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaReferencia").value(corte.toString())).andExpect(jsonPath("$.saldoActual").value(-100000));
        mvc.perform(get(RUTA + "/ajustes").header("Authorization", bearer(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.ajustes.length()").value(2)).andExpect(jsonPath("$.ajustes[0].motivo").value("Disminución"))
                .andExpect(jsonPath("$.ajustes[1].motivo").value("Aumento"));
        assertEquals(corte, perfiles.consultar(a.id()).fechaReferencia());
        importe("-100000", perfiles.consultar(a.id()).saldoActual());
        importe("-100000", dashboard.obtenerDashboard(a.id()).getPerfil().getSaldoActual());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ingreso WHERE usuario_idusuario=?", Integer.class, a.id()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM gasto WHERE usuario_idusuario=?", Integer.class, a.id()));
    }

    @Test void idempotenciaRepiteReciboSinReescribirInclusoDespuesDeOtroAjuste() throws Exception {
        var a = cuenta(); registrar(a, "100");
        String clave = UUID.randomUUID().toString(), cuerpo = ajuste("200.50", "Corrección", clave);
        String recibo = enviar(a, RUTA + "/ajustes", cuerpo).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        enviar(a, RUTA + "/ajustes", ajuste("300", "Segunda", UUID.randomUUID().toString())).andExpect(status().isOk());
        enviar(a, RUTA + "/ajustes", cuerpo).andExpect(status().isOk()).andExpect(content().json(recibo));
        enviar(a, RUTA + "/ajustes", ajuste("201", "Corrección", clave)).andExpect(status().isConflict());
        assertEquals(2, cantidadAjustes(a)); importe("300", vigente(a));
    }

    @Test void aislamientoYClavesIndependientesPorUsuario() throws Exception {
        var a = cuenta(); var b = cuenta(); registrar(a, "100"); registrar(b, "900");
        String clave = UUID.randomUUID().toString();
        enviar(a, RUTA + "/ajustes", ajuste("150", "Solo A", clave)).andExpect(status().isOk());
        mvc.perform(get(RUTA + "/ajustes").header("Authorization", bearer(b))).andExpect(status().isOk())
                .andExpect(jsonPath("$.ajustes.length()").value(0));
        enviar(b, RUTA + "/ajustes", ajuste("950", "Solo B", clave)).andExpect(status().isOk());
        mvc.perform(get(RUTA + "/ajustes").header("Authorization", bearer(a))).andExpect(status().isOk())
                .andExpect(jsonPath("$.ajustes.length()").value(1)).andExpect(jsonPath("$.ajustes[0].motivo").value("Solo A"));
        importe("150", vigente(a)); importe("950", vigente(b));
    }
}
