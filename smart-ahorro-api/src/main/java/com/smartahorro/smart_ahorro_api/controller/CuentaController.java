package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.CuentaPerfilRequest;
import com.smartahorro.smart_ahorro_api.dto.CuentaPerfilResponse;
import com.smartahorro.smart_ahorro_api.service.CuentaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/cuenta/perfil", produces = MediaType.APPLICATION_JSON_VALUE)
public class CuentaController {
    private final CuentaService cuentas;
    public CuentaController(CuentaService cuentas) { this.cuentas = cuentas; }

    @GetMapping
    public ResponseEntity<CuentaPerfilResponse> consultar(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(cuentas.consultar(Long.parseLong(jwt.getSubject())));
    }

    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CuentaPerfilResponse> actualizar(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CuentaPerfilRequest request) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(cuentas.actualizar(Long.parseLong(jwt.getSubject()), request));
    }
}
