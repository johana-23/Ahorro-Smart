package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.service.AdminRolService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/admin", produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminRolController {
    private final AdminRolService servicio;
    public AdminRolController(AdminRolService servicio) { this.servicio = servicio; }

    @GetMapping("/roles")
    public ResponseEntity<List<AdminRolResponse>> listar() { return ok(servicio.listar()); }
    @GetMapping("/roles/{id}")
    public ResponseEntity<AdminRolResponse> consultar(@PathVariable long id) { return ok(servicio.consultar(id)); }
    @GetMapping("/permisos")
    public ResponseEntity<List<AdminPermisoResponse>> catalogo() { return ok(servicio.catalogo()); }
    @PostMapping(value = "/roles", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdminRolResponse> crear(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AdminRolCrearRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).header("Cache-Control", "no-store")
                .body(servicio.crear(actor(jwt), jwt.getId(), request));
    }
    @PatchMapping(value = "/roles/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdminRolResponse> editar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody AdminRolEditarRequest request) {
        return ok(servicio.editar(actor(jwt), jwt.getId(), id, request));
    }
    @PutMapping(value = "/roles/{id}/permisos", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdminRolResponse> permisos(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody AdminRolPermisosRequest request) {
        return ok(servicio.cambiarPermisos(actor(jwt), jwt.getId(), id, request));
    }
    @PutMapping(value = "/usuarios/{id}/roles", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdminUsuarioResponse> asignar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody AdminUsuarioRolesRequest request) {
        return ok(servicio.cambiarRoles(actor(jwt), jwt.getId(), id, request));
    }
    private static long actor(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    private static <T> ResponseEntity<T> ok(T valor) { return ResponseEntity.ok().header("Cache-Control", "no-store").body(valor); }
}
