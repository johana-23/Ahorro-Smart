package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.NotificacionResponse;
import com.smartahorro.smart_ahorro_api.service.NotificacionService;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(value = "/api/v1/notificaciones", produces = MediaType.APPLICATION_JSON_VALUE)
public class NotificacionController {

    private final NotificacionService service;

    public NotificacionController(NotificacionService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<Page<NotificacionResponse>> listar(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamano) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.listar(usuarioId(jwt), pagina, tamano));
    }

    @GetMapping("/no-leidas")
    public ResponseEntity<Object> noLeidas(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(Map.of("noLeidas", service.contarNoLeidas(usuarioId(jwt))));
    }

    @PatchMapping("/{id}/leida")
    public ResponseEntity<NotificacionResponse> marcarLeida(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ResponseEntity.ok(service.marcarLeida(usuarioId(jwt), id));
    }

    @PatchMapping("/leidas")
    public ResponseEntity<Object> marcarTodas(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(Map.of("actualizadas", service.marcarTodasLeidas(usuarioId(jwt))));
    }

    private static Long usuarioId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token sin sujeto de usuario válido");
        }
        try {
            return Long.parseLong(jwt.getSubject().trim());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identificador de usuario inválido en token");
        }
    }
}