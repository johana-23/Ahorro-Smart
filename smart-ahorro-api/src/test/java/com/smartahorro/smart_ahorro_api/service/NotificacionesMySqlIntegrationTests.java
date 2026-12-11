package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class NotificacionesMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired NotificacionService notificaciones;

    @BeforeEach void proteger() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private long usuario() {
        return registro.register(new RegisterRequest("Usuario avisos", "avisos-"+UUID.randomUUID()+"@example.invalid", "ClavePrueba123"));
    }
    @Test void deduplicarSinReabrirNiCambiarMensaje() {
        long u = usuario();
        var original = notificaciones.registrarEvento(u, "progreso", "Avance del 25 %", "meta:1:25");
        assertEquals("no_leida", original.estado());
        assertEquals(1L, notificaciones.contarNoLeidas(u));
        var leida = notificaciones.marcarLeida(u, original.id());
        assertEquals("leida", leida.estado());
        assertEquals(leida, notificaciones.marcarLeida(u, original.id()));
        assertEquals(leida, notificaciones.registrarEvento(u, "progreso", "Otro texto", "meta:1:25"));
        assertEquals(0L, notificaciones.contarNoLeidas(u));
        assertEquals(1L, notificaciones.listar(u, null, 0, 15).totalElementos());
    }
    @Test void propiedadYClavePorUsuario() {
        long u = usuario(), otro = usuario();
        var a = notificaciones.registrarEvento(u, "alerta", "Cuota pendiente", "cuota:1");
        var b = notificaciones.registrarEvento(otro, "alerta", "Otro aviso", "cuota:1");
        assertNotEquals(a.id(), b.id());
        assertEquals(404, assertThrows(MovimientoException.class,
                () -> notificaciones.marcarLeida(otro, a.id())).status().value());
        assertEquals(b.id(), notificaciones.listar(otro, null, 0, 15).contenido().getFirst().id());
        assertEquals(1L, notificaciones.contarNoLeidas(u));
    }
    @Test void paginarFiltrarYOrdenar() {
        long u = usuario();
        var a = notificaciones.registrarEvento(u, "progreso", "Primer aviso", "meta:1:25");
        var b = notificaciones.registrarEvento(u, "meta_alcanzada", "Segundo aviso", "meta:1:100");
        notificaciones.marcarLeida(u, a.id());
        var primera = notificaciones.listar(u, null, 0, 1);
        assertEquals(2L, primera.totalElementos());
        assertEquals(2, primera.totalPaginas());
        assertEquals(b.id(), primera.contenido().getFirst().id());
        assertEquals(a.id(), notificaciones.listar(u, "leida", 0, 15).contenido().getFirst().id());
        assertEquals(b.id(), notificaciones.listar(u, "no_leida", 0, 15).contenido().getFirst().id());
    }
    @Test void validarEventosYPaginacion() {
        long u = usuario();
        assertThrows(MovimientoException.class, () -> notificaciones.registrarEvento(u, "otro", "Mensaje", "evento"));
        assertThrows(MovimientoException.class, () -> notificaciones.registrarEvento(u, "recordatorio", " ", "evento"));
        assertThrows(MovimientoException.class, () -> notificaciones.registrarEvento(u, "recordatorio", "Mensaje", null));
        assertThrows(MovimientoException.class, () -> notificaciones.listar(u, "otro", 0, 15));
        assertThrows(MovimientoException.class, () -> notificaciones.listar(u, null, 0, 51));
        assertEquals(0L, notificaciones.contarNoLeidas(u));
        notificaciones.registrarEvento(u, "progreso", "Mensaje", "evento");
        assertEquals(409, assertThrows(MovimientoException.class,
                () -> notificaciones.registrarEvento(u, "alerta", "Mensaje", "evento")).status().value());
    }
}
