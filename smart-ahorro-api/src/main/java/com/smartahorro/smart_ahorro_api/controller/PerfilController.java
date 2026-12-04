package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.PerfilRequest;
import com.smartahorro.smart_ahorro_api.dto.PerfilResponse;
import com.smartahorro.smart_ahorro_api.service.PerfilService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/perfil", produces = MediaType.APPLICATION_JSON_VALUE)
public class PerfilController {
    private final PerfilService perfiles;

    public PerfilController(PerfilService perfiles) {
        this.perfiles = perfiles;
    }

    @GetMapping
    public ResponseEntity<PerfilResponse> consultar(@AuthenticationPrincipal Jwt jwt) {
        return respuesta(perfiles.consultar(Long.parseLong(jwt.getSubject())));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PerfilResponse> actualizar(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PerfilRequest datos) {
        return respuesta(perfiles.actualizar(Long.parseLong(jwt.getSubject()), datos));
    }

    private ResponseEntity<PerfilResponse> respuesta(PerfilResponse perfil) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(perfil);
    }
}
