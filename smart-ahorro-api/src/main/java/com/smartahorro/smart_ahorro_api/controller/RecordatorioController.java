package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.ConfiguracionRecordatorioRequest;
import com.smartahorro.smart_ahorro_api.dto.ConfiguracionRecordatorioResponse;
import com.smartahorro.smart_ahorro_api.service.RecordatorioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(value = "/api/v1/recordatorios/configuracion", produces = MediaType.APPLICATION_JSON_VALUE)
public class RecordatorioController {

    private final RecordatorioService service;

    public RecordatorioController(RecordatorioService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ConfiguracionRecordatorioResponse> consultar(@AuthenticationPrincipal Jwt jwt) {
        Long idUsuario = usuarioId(jwt);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.consultar(idUsuario));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ConfiguracionRecordatorioResponse> guardar(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ConfiguracionRecordatorioRequest request) {
        Long idUsuario = usuarioId(jwt);
        return ResponseEntity.ok(service.guardar(idUsuario, request));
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