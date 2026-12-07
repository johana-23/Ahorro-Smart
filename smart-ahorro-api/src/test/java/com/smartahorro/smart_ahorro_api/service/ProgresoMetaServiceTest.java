package com.smartahorro.smart_ahorro_api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.service.NotificacionService.NuevaNotificacion;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProgresoMetaServiceTest {

    @Mock NotificacionService notificaciones;
    ProgresoMetaService servicio;

    @BeforeEach void preparar() { servicio = new ProgresoMetaService(notificaciones); }

    private MetaAhorro meta(String actual, String objetivo, LocalDate inicio, int plazoMeses) {
        MetaAhorro m = BeanUtils.instantiateClass(MetaAhorro.class);
        ReflectionTestUtils.setField(m, "id", 7L);
        ReflectionTestUtils.setField(m, "usuarioId", 3L);
        ReflectionTestUtils.setField(m, "nombreMeta", "Viaje");
        ReflectionTestUtils.setField(m, "montoActual", new BigDecimal(actual));
        ReflectionTestUtils.setField(m, "montoObjetivo", new BigDecimal(objetivo));
        ReflectionTestUtils.setField(m, "fechaInicio", inicio);
        ReflectionTestUtils.setField(m, "plazoMeses", plazoMeses);
        return m;
    }

    private NuevaNotificacion capturar() {
        ArgumentCaptor<NuevaNotificacion> c = ArgumentCaptor.forClass(NuevaNotificacion.class);
        verify(notificaciones).registrar(c.capture());
        return c.getValue();
    }

    @Test void progresoGeneraNotificacionDelPropietario() {
        when(notificaciones.registrar(any())).thenReturn(true);
        assertTrue(servicio.evaluar(meta("500", "1000", LocalDate.now().minusDays(10), 6)));
        NuevaNotificacion n = capturar();
        assertEquals(3L, n.usuarioId());
        assertEquals("PROGRESO", n.tipo());
        assertEquals("PROGRESO_50:7", n.claveEvento());
    }

    @Test void mismoEventoNoSeDuplica() {
        when(notificaciones.registrar(any())).thenReturn(true, false);
        MetaAhorro m = meta("500", "1000", LocalDate.now().minusDays(10), 6);
        assertTrue(servicio.evaluar(m));
        assertFalse(servicio.evaluar(m));   // el servicio responde "ya existía"
        // ambas veces se usa la MISMA clave: la BD (índice único) es la que impide el duplicado
        ArgumentCaptor<NuevaNotificacion> c = ArgumentCaptor.forClass(NuevaNotificacion.class);
        verify(notificaciones, times(2)).registrar(c.capture());
        assertEquals(c.getAllValues().get(0).claveEvento(), c.getAllValues().get(1).claveEvento());
    }

    @Test void metaAlcanzadaIncluyeResumen() {
        when(notificaciones.registrar(any())).thenReturn(true);
        servicio.evaluar(meta("1000", "1000", LocalDate.now().minusDays(30), 6));
        NuevaNotificacion n = capturar();
        assertEquals("META_ALCANZADA", n.tipo());
        assertEquals("META_ALCANZADA:7", n.claveEvento());
        assertEquals(0, new BigDecimal("1000").compareTo(n.montoAhorrado()));
        assertEquals(30, n.diasEmpleados());
        assertEquals("A_TIEMPO", n.estadoCumplimiento());
    }

    @Test void metaFueraDePlazoSeMarcaConRetraso() {
        when(notificaciones.registrar(any())).thenReturn(true);
        servicio.evaluar(meta("1200", "1000", LocalDate.now().minusMonths(8), 6));
        assertEquals("CON_RETRASO", capturar().estadoCumplimiento());
    }

    @Test void sinHitoNoGeneraNada() {
        assertFalse(servicio.evaluar(meta("100", "1000", LocalDate.now(), 6)));
        verifyNoInteractions(notificaciones);
    }
}
