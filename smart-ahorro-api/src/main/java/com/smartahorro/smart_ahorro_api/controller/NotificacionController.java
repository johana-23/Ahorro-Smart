package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.entity.Notificacion;
import com.smartahorro.smart_ahorro_api.repository.NotificacionRepository;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notificaciones")
@CrossOrigin
public class NotificacionController {

    private final NotificacionRepository notificacionRepository;

    public NotificacionController(
            NotificacionRepository notificacionRepository
    ) {
        this.notificacionRepository = notificacionRepository;
    }

    @GetMapping("/{usuarioId}")
    public ResponseEntity<List<Notificacion>> listarNotificaciones(
            @PathVariable Long usuarioId
    ) {
        return ResponseEntity.ok(
                notificacionRepository.findByUsuarioIdOrderByFechaEnvioDesc(usuarioId)
        );
    }
}