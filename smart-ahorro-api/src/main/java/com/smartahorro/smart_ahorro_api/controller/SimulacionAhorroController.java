package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.SimulacionMetaResponse;
import com.smartahorro.smart_ahorro_api.dto.SimularMetaRequest;
import com.smartahorro.smart_ahorro_api.service.SimulacionAhorroService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/metas/{id}/simulacion", produces = MediaType.APPLICATION_JSON_VALUE)
public class SimulacionAhorroController {
    private final SimulacionAhorroService simulaciones;
    public SimulacionAhorroController(SimulacionAhorroService simulaciones) { this.simulaciones = simulaciones; }

    @GetMapping
    public ResponseEntity<SimulacionMetaResponse> consultar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return comparar(jwt, id, new SimularMetaRequest(List.of()));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SimulacionMetaResponse> simular(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody SimularMetaRequest datos) {
        return comparar(jwt, id, datos);
    }

    private ResponseEntity<SimulacionMetaResponse> comparar(Jwt jwt, long id, SimularMetaRequest datos) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(simulaciones.comparar(Long.parseLong(jwt.getSubject()), id, datos));
    }
}
