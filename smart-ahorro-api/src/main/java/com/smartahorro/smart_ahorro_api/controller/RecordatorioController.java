package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.ConfiguracionRecordatorioRequest;
import com.smartahorro.smart_ahorro_api.dto.ConfiguracionRecordatorioResponse;
import com.smartahorro.smart_ahorro_api.service.RecordatorioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/recordatorios/configuracion", produces = MediaType.APPLICATION_JSON_VALUE)
public class RecordatorioController {

    private final RecordatorioService service;

    public RecordatorioController(RecordatorioService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ConfiguracionRecordatorioResponse> consultar(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.consultar(Long.parseLong(jwt.getSubject())));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ConfiguracionRecordatorioResponse> guardar(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ConfiguracionRecordatorioRequest request) {
        return ResponseEntity.ok(service.guardar(Long.parseLong(jwt.getSubject()), request));
    }
}
