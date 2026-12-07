package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.NotificacionResponse;
import com.smartahorro.smart_ahorro_api.repository.NotificacionRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificacionService {

    public static final String TIPO_PROGRESO = "PROGRESO";
    public static final String TIPO_META_ALCANZADA = "META_ALCANZADA";

    /** Datos de una notificación nueva. claveEvento identifica el evento y evita duplicados. */
    public record NuevaNotificacion(Long usuarioId, Long metaId, String tipo, String claveEvento,
            String titulo, String mensaje, BigDecimal montoAhorrado, Integer diasEmpleados,
            String estadoCumplimiento) {}

    private final NotificacionRepository notificaciones;

    public NotificacionService(NotificacionRepository notificaciones) {
        this.notificaciones = notificaciones;
    }

    /** @return true si se creó; false si ese evento ya existía (no se duplica). */
    @Transactional
    public boolean registrar(NuevaNotificacion n) {
        int filas = notificaciones.insertarSiNoExiste(n.usuarioId(), n.metaId(), n.tipo(), n.claveEvento(),
                n.titulo(), n.mensaje(), n.montoAhorrado(), n.diasEmpleados(), n.estadoCumplimiento(),
                LocalDateTime.now(ZoneId.of("America/Bogota")));
        return filas > 0;
    }

    @Transactional(readOnly = true)
    public Page<NotificacionResponse> listar(Long usuarioId, int pagina, int tamano) {
        int size = Math.min(Math.max(tamano, 1), 50);
        return notificaciones
                .findByUsuarioIdOrderByFechaCreacionDescIdDesc(usuarioId, PageRequest.of(Math.max(pagina, 0), size))
                .map(NotificacionResponse::desde);
    }

    @Transactional(readOnly = true)
    public long contarNoLeidas(Long usuarioId) {
        return notificaciones.countByUsuarioIdAndLeidaFalse(usuarioId);
    }

    @Transactional
    public NotificacionResponse marcarLeida(Long usuarioId, Long notificacionId) {
        var n = notificaciones.findByIdAndUsuarioId(notificacionId, usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notificación no encontrada"));
        n.marcarLeida();
        return NotificacionResponse.desde(n);
    }

    @Transactional
    public int marcarTodasLeidas(Long usuarioId) {
        return notificaciones.marcarTodasLeidas(usuarioId);
    }
}
