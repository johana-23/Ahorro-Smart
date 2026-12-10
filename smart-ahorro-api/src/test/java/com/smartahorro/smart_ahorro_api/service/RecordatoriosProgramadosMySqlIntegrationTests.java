package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.PreferenciaRecordatorioRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.repository.PreferenciaRecordatorioRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "smart-ahorro.recordatorios.programador.habilitado=false")
class RecordatoriosProgramadosMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired PreferenciaRecordatorioService preferencias;
    @Autowired PreferenciaRecordatorioRepository repo;
    @Autowired GeneracionRecordatorioService generador;
    @Autowired NotificacionService avisos;

    @BeforeEach void proteger() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private long usuario() {
        return registro.register(new RegisterRequest("Usuario programado", "programado-" + UUID.randomUUID() + "@example.invalid", "ClavePrueba123"));
    }
    private long cantidad(long u) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notificacion WHERE usuario_idusuario=? AND tipo_notificacion='recordatorio'", Long.class, u);
    }
    @Test void sinPreferenciaODesactivadaNoGenera() {
        long u = usuario();
        assertFalse(generador.generar(u));
        preferencias.actualizar(u, new PreferenciaRecordatorioRequest(false, "diaria", "00:00"));
        assertFalse(generador.generar(u));
        assertNull(preferencias.consultar(u).fechaUltimaGeneracion());
        assertEquals(0L, cantidad(u));
    }
    @Test void recuperaSoloUltimoYConservaLectura() {
        long u = usuario();
        preferencias.actualizar(u, new PreferenciaRecordatorioRequest(true, "diaria", "00:00"));
        jdbc.update("UPDATE preferencia_recordatorio SET fecha_ultima_generacion=? WHERE usuario_idusuario=?", LocalDateTime.of(2000, 1, 1, 0, 0), u);
        assertTrue(generador.generar(u));
        var ultima = preferencias.consultar(u).fechaUltimaGeneracion();
        assertNotNull(ultima);
        assertEquals(1L, cantidad(u));
        var n = avisos.listar(u, null, 0, 15).contenido().getFirst();
        avisos.marcarLeida(u, n.id());
        assertFalse(generador.generar(u));
        preferencias.actualizar(u, new PreferenciaRecordatorioRequest(true, "diaria", "23:59"));
        assertFalse(generador.generar(u));
        assertEquals(ultima, preferencias.consultar(u).fechaUltimaGeneracion());
        assertEquals(1L, cantidad(u));
        assertEquals(0L, avisos.contarNoLeidas(u));
    }
    @Test void dosEjecucionesConcurrentesNoDuplican() throws Exception {
        long u = usuario();
        preferencias.actualizar(u, new PreferenciaRecordatorioRequest(true, "diaria", "00:00"));
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> generador.generar(u));
            var b = pool.submit(() -> generador.generar(u));
            assertNotEquals(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
        }
        assertEquals(1L, cantidad(u));
    }
    @Test void candidatosIncluyenPreferenciasHabilitadasYCuotasAunqueNoHayaPreferencia() {
        long desactivado = usuario(), habilitado = usuario(), vencido = usuario();
        preferencias.actualizar(desactivado, new PreferenciaRecordatorioRequest(false, "diaria", "00:00"));
        preferencias.actualizar(habilitado, new PreferenciaRecordatorioRequest(true, "diaria", "00:00"));
        var hoy = MovimientoFinancieroService.ahora().toLocalDate();
        jdbc.update("INSERT INTO meta_ahorro(nombre_meta,monto_objetivo,fecha_inicio,plazo_meses,usuario_idusuario) VALUES ('Meta recordatorio',1000,?,6,?)", hoy.minusMonths(1), vencido);
        long m = jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=?", Long.class, vencido);
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio) VALUES (?,100,'mensual',?)", m, hoy.minusMonths(1));
        long p = jdbc.queryForObject("SELECT idplan FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=?", Long.class, m);
        jdbc.update("INSERT INTO aporte_programado(plan_ahorro_idplan,fecha_programada,monto_esperado) VALUES (?,?,100)", p, hoy.minusDays(1));
        var candidatos = repo.usuariosParaProcesar(desactivado - 1, hoy, 100);
        assertFalse(candidatos.contains(desactivado));
        assertTrue(candidatos.contains(habilitado));
        assertTrue(candidatos.contains(vencido));
        assertFalse(generador.generar(vencido));
    }
}
