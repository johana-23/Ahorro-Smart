package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.ConfirmarPlanRequest;
import com.smartahorro.smart_ahorro_api.dto.ProponerPlanRequest;
import com.smartahorro.smart_ahorro_api.dto.MovimientoConfirmacionResponse;
import com.smartahorro.smart_ahorro_api.service.PlanAhorroService;
import com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
public class PlanAhorroController {
    private final PlanAhorroService planes;
    public PlanAhorroController(PlanAhorroService planes) { this.planes = planes; }
    private long usuario(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    private <T> ResponseEntity<T> respuesta(T datos) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(datos);
    }

    @GetMapping("/metas/{id}/planes")
    public ResponseEntity<PlanAhorroService.Historial> listar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return respuesta(planes.listar(usuario(jwt), id));
    }
    @PostMapping(value = "/metas/{id}/planes/propuesta", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PlanAhorroService.Propuesta> proponer(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody ProponerPlanRequest datos) {
        return respuesta(planes.proponer(usuario(jwt), id, datos.frecuencia(), datos.montoAporte() == null
                ? null : MovimientoFinancieroService.monto(datos.montoAporte())));
    }
    @PostMapping(value = "/metas/{id}/planes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> confirmar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody ConfirmarPlanRequest datos) {
        var resultado = planes.confirmar(usuario(jwt), id, datos);
        return ResponseEntity.status(resultado.solicitudRepetida() ? HttpStatus.OK : HttpStatus.CREATED)
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(resultado);
    }
    @GetMapping("/planes/{id}/aportes-programados")
    public ResponseEntity<PlanAhorroService.Detalle> detalle(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return respuesta(planes.detalle(usuario(jwt), id));
    }
    @PostMapping("/planes/{id}/pausa")
    public ResponseEntity<PlanAhorroService.EstadoPlan> pausar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        long u = usuario(jwt);
        return respuesta(new PlanAhorroService.EstadoPlan(u, planes.pausar(u, id)));
    }
    @PostMapping("/planes/{id}/finalizacion")
    public ResponseEntity<PlanAhorroService.EstadoPlan> finalizar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        long u = usuario(jwt);
        return respuesta(new PlanAhorroService.EstadoPlan(u, planes.finalizar(u, id)));
    }
}
