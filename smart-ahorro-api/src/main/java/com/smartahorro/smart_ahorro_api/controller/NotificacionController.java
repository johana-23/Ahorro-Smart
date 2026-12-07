package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.service.NotificacionService;
import com.smartahorro.smart_ahorro_api.service.PreferenciaRecordatorioService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/notificaciones", produces = MediaType.APPLICATION_JSON_VALUE)
public class NotificacionController {
    private final NotificacionService notificaciones;
    private final PreferenciaRecordatorioService preferencias;

    public NotificacionController(NotificacionService notificaciones, PreferenciaRecordatorioService preferencias) {
        this.notificaciones = notificaciones;
        this.preferencias = preferencias;
    }

    public record Conteo(long usuarioId, long noLeidas) {}
    private long usuario(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    private <T> ResponseEntity<T> respuesta(T datos) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(datos);
    }

    @GetMapping
    public ResponseEntity<PaginaResponse<NotificacionResponse>> listar(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String estado,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "15") int tamano) {
        return respuesta(notificaciones.listar(usuario(jwt), estado, pagina, tamano));
    }

    @GetMapping("/no-leidas")
    public ResponseEntity<Conteo> contar(@AuthenticationPrincipal Jwt jwt) {
        long u = usuario(jwt);
        return respuesta(new Conteo(u, notificaciones.contarNoLeidas(u)));
    }

    @PostMapping("/{id}/leida")
    public ResponseEntity<NotificacionResponse> marcarLeida(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return respuesta(notificaciones.marcarLeida(usuario(jwt), id));
    }

    @GetMapping("/preferencias")
    public ResponseEntity<PreferenciaRecordatorioResponse> consultarPreferencias(@AuthenticationPrincipal Jwt jwt) {
        return respuesta(preferencias.consultar(usuario(jwt)));
    }

    @PutMapping(value = "/preferencias", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PreferenciaRecordatorioResponse> actualizarPreferencias(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PreferenciaRecordatorioRequest datos) {
        return respuesta(preferencias.actualizar(usuario(jwt), datos));
    }
}
