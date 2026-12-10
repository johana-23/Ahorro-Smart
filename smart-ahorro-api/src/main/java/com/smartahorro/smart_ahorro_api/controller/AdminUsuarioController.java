package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.service.AdminUsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/admin/usuarios", produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminUsuarioController {
    private final AdminUsuarioService usuarios;
    public AdminUsuarioController(AdminUsuarioService usuarios) { this.usuarios = usuarios; }

    @GetMapping
    public ResponseEntity<PaginaAdministrativa<AdminUsuarioResponse>> listar(
            @RequestParam(defaultValue = "") String busqueda,
            @RequestParam(required = false) Boolean activo,
            @RequestParam(defaultValue = "") String rol,
            @RequestParam(defaultValue = "1") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(usuarios.listar(busqueda, activo, rol, pagina, tamano));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminUsuarioResponse> consultar(@PathVariable long id) {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(usuarios.consultar(id));
    }

    @PatchMapping(value = "/{id}/estado", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdminUsuarioResponse> estado(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long id, @Valid @RequestBody AdminUsuarioEstadoRequest request) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(usuarios.cambiarEstado(Long.parseLong(jwt.getSubject()), jwt.getId(), id, request));
    }
}
