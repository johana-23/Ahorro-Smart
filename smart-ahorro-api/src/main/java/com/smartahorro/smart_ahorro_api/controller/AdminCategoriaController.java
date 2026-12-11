package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.service.AdminCategoriaService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1/admin/categorias", produces=MediaType.APPLICATION_JSON_VALUE)
public class AdminCategoriaController {
    private final AdminCategoriaService servicio;
    public AdminCategoriaController(AdminCategoriaService servicio) { this.servicio = servicio; }

    @GetMapping
    public ResponseEntity<List<AdminCategoriaResponse>> listar() {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(servicio.listar());
    }
    @PostMapping(consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdminCategoriaResponse> crear(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AdminCategoriaCrearRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).header("Cache-Control", "no-store")
                .body(servicio.crear(Long.parseLong(jwt.getSubject()), jwt.getId(), req));
    }
    @PatchMapping(value="/{id}", consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdminCategoriaResponse> editar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody AdminCategoriaEditarRequest req) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(servicio.editar(Long.parseLong(jwt.getSubject()), jwt.getId(), id, req));
    }
}
