package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.PreferenciaRecordatorioRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PreferenciasRecordatorioMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired PreferenciaRecordatorioService preferencias;
    @Autowired NotificacionService avisos;

    @BeforeEach void proteger() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private long usuario() {
        return registro.register(new RegisterRequest("Usuario recordatorio", "recordatorio-"+UUID.randomUUID()+"@example.invalid", "ClavePrueba123"));
    }
    private long filas(long u) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM preferencia_recordatorio WHERE usuario_idusuario = ?", Long.class, u);
    }
    @Test void consultaInicialSinEscrituraYConfiguracionExplicita() {
        long u = usuario();
        var inicial = preferencias.consultar(u);
        assertFalse(inicial.configurada());
        assertFalse(inicial.habilitado());
        assertEquals("semanal", inicial.frecuencia());
        assertEquals("09:00", inicial.horaPreferida());
        assertNull(inicial.fechaUltimaGeneracion());
        assertEquals(0L, filas(u));
        var creada = preferencias.actualizar(u, new PreferenciaRecordatorioRequest(true, "diaria", "07:30"));
        assertEquals(u, creada.usuarioId());
        assertTrue(creada.configurada());
        assertTrue(creada.habilitado());
        assertEquals("diaria", creada.frecuencia());
        assertEquals("07:30", creada.horaPreferida());
        assertEquals(creada, preferencias.consultar(u));
        assertEquals(1L, filas(u));
        assertEquals(0L, avisos.contarNoLeidas(u));
    }
    @Test void actualizarSinDuplicarNiBorrarUltimaGeneracion() {
        long u = usuario();
        preferencias.actualizar(u, new PreferenciaRecordatorioRequest(true, "semanal", "09:00"));
        LocalDateTime ultima = LocalDateTime.of(2026, 12, 1, 9, 0);
        jdbc.update("UPDATE preferencia_recordatorio SET fecha_ultima_generacion = ? WHERE usuario_idusuario = ?", ultima, u);
        var datos = new PreferenciaRecordatorioRequest(false, "mensual", "23:59");
        var cambiada = preferencias.actualizar(u, datos);
        assertFalse(cambiada.habilitado());
        assertEquals(ultima, cambiada.fechaUltimaGeneracion());
        assertEquals("23:59", cambiada.horaPreferida());
        assertEquals(cambiada, preferencias.actualizar(u, datos));
        var reactivada = preferencias.actualizar(u, new PreferenciaRecordatorioRequest(true, "diaria", "00:00"));
        assertTrue(reactivada.habilitado());
        assertEquals(ultima, reactivada.fechaUltimaGeneracion());
        assertEquals(1L, filas(u));
    }
    @Test void preferenciasIndependientesYAlertasNoAfectadas() {
        long u = usuario(), otro = usuario();
        preferencias.actualizar(u, new PreferenciaRecordatorioRequest(false, "semanal", "09:00"));
        preferencias.actualizar(otro, new PreferenciaRecordatorioRequest(true, "mensual", "10:00"));
        assertFalse(preferencias.consultar(u).habilitado());
        assertTrue(preferencias.consultar(otro).habilitado());
        avisos.registrarEvento(u, "progreso", "Hito alcanzado", "meta:1:25");
        avisos.registrarEvento(u, "alerta", "Cuota pendiente", "cuota:1:incumplimiento");
        assertEquals(2L, avisos.contarNoLeidas(u));
        assertEquals(0L, avisos.contarNoLeidas(otro));
    }
    @Test void rechazarConfiguracionesInvalidasSinEscrituras() {
        long u = usuario();
        for (var datos : new PreferenciaRecordatorioRequest[]{
                new PreferenciaRecordatorioRequest(null, "diaria", "09:00"),
                new PreferenciaRecordatorioRequest(true, null, "09:00"),
                new PreferenciaRecordatorioRequest(true, "otra", "09:00"),
                new PreferenciaRecordatorioRequest(true, "diaria", null),
                new PreferenciaRecordatorioRequest(true, "diaria", "24:00"),
                new PreferenciaRecordatorioRequest(true, "diaria", "09:60"),
                new PreferenciaRecordatorioRequest(true, "diaria", "09:00:00")}) {
            assertEquals(400, assertThrows(MovimientoException.class,
                    () -> preferencias.actualizar(u, datos)).status().value());
        }
        assertEquals(0L, filas(u));
    }
}
