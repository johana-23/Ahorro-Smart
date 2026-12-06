package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.AjusteSaldoInicialRequest;
import com.smartahorro.smart_ahorro_api.dto.SaldoInicialRequest;
import com.smartahorro.smart_ahorro_api.dto.SaldoInicialResponse;
import com.smartahorro.smart_ahorro_api.service.SaldoInicialService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/saldo-inicial", produces = MediaType.APPLICATION_JSON_VALUE)
public class SaldoInicialController {
    private final SaldoInicialService saldos;
    public SaldoInicialController(SaldoInicialService saldos) { this.saldos = saldos; }

    @GetMapping
    public ResponseEntity<SaldoInicialResponse> consultar(@AuthenticationPrincipal Jwt jwt) {
        return respuesta(HttpStatus.OK, saldos.consultar(Long.parseLong(jwt.getSubject())));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SaldoInicialResponse> registrar(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SaldoInicialRequest datos) {
        return respuesta(HttpStatus.CREATED, saldos.registrar(Long.parseLong(jwt.getSubject()), datos));
    }

    @GetMapping("/ajustes")
    public ResponseEntity<SaldoInicialResponse.Historial> historial(@AuthenticationPrincipal Jwt jwt) {
        return respuesta(HttpStatus.OK, saldos.historial(Long.parseLong(jwt.getSubject())));
    }

    @PostMapping(value = "/ajustes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SaldoInicialResponse.ConfirmacionAjuste> ajustar(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AjusteSaldoInicialRequest datos) {
        return respuesta(HttpStatus.OK, saldos.ajustar(Long.parseLong(jwt.getSubject()), datos));
    }

    private <T> ResponseEntity<T> respuesta(HttpStatus status, T cuerpo) {
        return ResponseEntity.status(status).header(HttpHeaders.CACHE_CONTROL, "no-store").body(cuerpo);
    }
}
