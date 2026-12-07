package com.smartahorro.smart_ahorro_api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartahorro.smart_ahorro_api.repository.NotificacionRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class NotificacionServiceTest {

    @Mock NotificacionRepository repo;
    @InjectMocks NotificacionService servicio;

    @Test void usuarioNoPuedeMarcarNotificacionAjena() {
        when(repo.findByIdAndUsuarioId(10L, 2L)).thenReturn(Optional.empty()); // la 10 es de otro usuario
        var ex = assertThrows(ResponseStatusException.class, () -> servicio.marcarLeida(2L, 10L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test void marcarTodasSoloAfectaAlPropietario() {
        when(repo.marcarTodasLeidas(2L)).thenReturn(3);
        assertEquals(3, servicio.marcarTodasLeidas(2L));
        verify(repo).marcarTodasLeidas(2L);
        verifyNoMoreInteractions(repo);
    }

    @Test void contadorEsPorUsuario() {
        when(repo.countByUsuarioIdAndLeidaFalse(2L)).thenReturn(4L);
        assertEquals(4L, servicio.contarNoLeidas(2L));
    }
}
