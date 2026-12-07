package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.service.AporteMetaService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/metas/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
public class AporteMetaController {
    private final AporteMetaService aportes;
    public AporteMetaController(AporteMetaService aportes) { this.aportes = aportes; }
    private long usuario(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    private ResponseEntity<MovimientoConfirmacionResponse> confirmar(MovimientoConfirmacionResponse resultado, boolean nuevo) {
        return ResponseEntity.status(nuevo && !resultado.solicitudRepetida() ? HttpStatus.CREATED : HttpStatus.OK)
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(resultado);
    }
    @GetMapping("/aportes")
    public ResponseEntity<AporteMetaService.Historial> historial(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(aportes.historial(usuario(jwt), id, page, size));
    }
    @PostMapping(value = "/aportes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> registrar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody RegistrarAporteRequest datos) {
        return confirmar(aportes.registrar(usuario(jwt), id, datos), true);
    }
    @PostMapping(value = "/cancelacion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> cancelar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody CancelarMetaRequest datos) {
        return confirmar(aportes.cancelar(usuario(jwt), id, datos), false);
    }
    @PostMapping(value = "/devoluciones", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> devolver(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody DevolverAportesRequest datos) {
        return confirmar(aportes.devolverRetenidos(usuario(jwt), id, datos), true);
    }
    @PostMapping(value = "/aportes/{aporte}/reversion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> revertir(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @PathVariable long aporte, @Valid @RequestBody CorregirAporteRequest datos) {
        return confirmar(aportes.corregirEnMeta(usuario(jwt), id, aporte, datos, false), true);
    }
    @PostMapping(value = "/aportes/{aporte}/compensacion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> compensar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @PathVariable long aporte, @Valid @RequestBody CorregirAporteRequest datos) {
        return confirmar(aportes.corregirEnMeta(usuario(jwt), id, aporte, datos, true), true);
    }
    @PostMapping(value = "/ajustes-ahorro-inicial", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> ajustar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody AjustarAhorroInicialRequest datos) {
        return confirmar(aportes.ajustarAhorroInicial(usuario(jwt), id, datos), true);
    }
}
