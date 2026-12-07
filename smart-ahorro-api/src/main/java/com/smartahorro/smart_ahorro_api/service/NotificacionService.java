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
    private static final ZoneId ZONA_BOGOTA = ZoneId.of("America/Bogota");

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
        if (n == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los datos de la notificación son obligatorios");
        }
        validarId(n.usuarioId(), "El identificador de usuario es obligatorio");
        validarTextoObligatorio(n.tipo(), "El tipo de notificación es obligatorio");
        validarTextoObligatorio(n.claveEvento(), "La clave de evento es obligatoria");
        validarTextoObligatorio(n.titulo(), "El título de la notificación es obligatorio");
        validarTextoObligatorio(n.mensaje(), "El mensaje de la notificación es obligatorio");

        int filas = notificaciones.insertarSiNoExiste(
                n.usuarioId(),
                n.metaId(),
                n.tipo().trim(),
                n.claveEvento().trim(),
                n.titulo().trim(),
                n.mensaje().trim(),
                n.montoAhorrado(),
                n.diasEmpleados(),
                n.estadoCumplimiento(),
                LocalDateTime.now(ZONA_BOGOTA));
        return filas > 0;
    }

    @Transactional(readOnly = true)
    public Page<NotificacionResponse> listar(Long usuarioId, int pagina, int tamano) {
        validarId(usuarioId, "El identificador de usuario es obligatorio");
        int size = Math.min(Math.max(tamano, 1), 50);
        return notificaciones
                .findByUsuarioIdOrderByFechaCreacionDescIdDesc(usuarioId, PageRequest.of(Math.max(pagina, 0), size))
                .map(NotificacionResponse::desde);
    }

    @Transactional(readOnly = true)
    public long contarNoLeidas(Long usuarioId) {
        validarId(usuarioId, "El identificador de usuario es obligatorio");
        return notificaciones.countByUsuarioIdAndLeidaFalse(usuarioId);
    }

    @Transactional
    public NotificacionResponse marcarLeida(Long usuarioId, Long notificacionId) {
        validarId(usuarioId, "El identificador de usuario es obligatorio");
        validarId(notificacionId, "El identificador de notificación es obligatorio");
        var n = notificaciones.findByIdAndUsuarioId(notificacionId, usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notificación no encontrada"));
        n.marcarLeida();
        return NotificacionResponse.desde(n);
    }

    @Transactional
    public int marcarTodasLeidas(Long usuarioId) {
        validarId(usuarioId, "El identificador de usuario es obligatorio");
        return notificaciones.marcarTodasLeidas(usuarioId);
    }

    private static void validarId(Long id, String mensaje) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
        }
    }

    private static void validarTextoObligatorio(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
        }
    }
}