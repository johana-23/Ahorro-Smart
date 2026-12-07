package com.smartahorro.smart_ahorro_api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.smartahorro.smart_ahorro_api.entity.ConfiguracionRecordatorio;
import com.smartahorro.smart_ahorro_api.repository.ConfiguracionRecordatorioRepository;
import com.smartahorro.smart_ahorro_api.service.NotificacionService.NuevaNotificacion;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RecordatorioServiceTest {

    private static final LocalDateTime LUNES_9 = LocalDateTime.of(2026, 12, 7, 9, 15);

    @Mock ConfiguracionRecordatorioRepository configuraciones;
    @Mock NotificacionService notificaciones;
    @InjectMocks RecordatorioService servicio;

    private ConfiguracionRecordatorio config(long usuario, String frecuencia, int hora) {
        return new ConfiguracionRecordatorio(usuario, true, frecuencia, 1, 7, hora);
    }

    @Test void generaRecordatorioSegunConfiguracionDelUsuario() {
        when(configuraciones.findByActivoTrue()).thenReturn(List.of(config(5L, "DIARIA", 9)));
        when(configuraciones.contarMetasEnCurso(5L)).thenReturn(2L);
        when(notificaciones.registrar(any())).thenReturn(true);

        assertEquals(1, servicio.generarPendientes(LUNES_9));

        ArgumentCaptor<NuevaNotificacion> c = ArgumentCaptor.forClass(NuevaNotificacion.class);
        verify(notificaciones).registrar(c.capture());
        assertEquals(5L, c.getValue().usuarioId());
        assertEquals("RECORDATORIO", c.getValue().tipo());
        assertEquals("RECORDATORIO:2026-12-07", c.getValue().claveEvento());
    }

    @Test void noRecuerdaFueraDeLaHoraConfigurada() {
        when(configuraciones.findByActivoTrue()).thenReturn(List.of(config(5L, "DIARIA", 18)));
        assertEquals(0, servicio.generarPendientes(LUNES_9));
        verifyNoInteractions(notificaciones);
    }

    @Test void noRecuerdaSiNoHayMetasEnCurso() {
        when(configuraciones.findByActivoTrue()).thenReturn(List.of(config(5L, "DIARIA", 9)));
        when(configuraciones.contarMetasEnCurso(5L)).thenReturn(0L);
        assertEquals(0, servicio.generarPendientes(LUNES_9));
        verifyNoInteractions(notificaciones);
    }

    @Test void elMismoPeriodoNoSeRepite() {
        when(configuraciones.findByActivoTrue()).thenReturn(List.of(config(5L, "SEMANAL", 9)));
        when(configuraciones.contarMetasEnCurso(5L)).thenReturn(1L);
        when(notificaciones.registrar(any())).thenReturn(true, false); // la segunda vez ya existía

        assertEquals(1, servicio.generarPendientes(LUNES_9));
        assertEquals(0, servicio.generarPendientes(LUNES_9.plusMinutes(20)));
    }
}
