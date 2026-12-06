package com.smartahorro.smart_ahorro_api.controller;
import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.service.IngresoService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping(value="/api/v1/ingresos",produces=MediaType.APPLICATION_JSON_VALUE)
public class IngresoController {
    private final IngresoService service;
    public IngresoController(IngresoService service) { this.service=service; }
    private long usuario(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    private <T> ResponseEntity<T> respuesta(HttpStatus estado,T cuerpo) { return ResponseEntity.status(estado).header(HttpHeaders.CACHE_CONTROL,"no-store").body(cuerpo); }
    @GetMapping
    public ResponseEntity<PaginaResponse<IngresoResponse>> listar(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size) {
        return respuesta(HttpStatus.OK,service.listar(usuario(jwt),page,size));
    }
    @GetMapping("/{id}")
    public ResponseEntity<IngresoResponse> consultar(@AuthenticationPrincipal Jwt jwt,@PathVariable long id) { return respuesta(HttpStatus.OK,service.consultar(usuario(jwt),id)); }
    @PostMapping(consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> registrar(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody IngresoRequest datos) {
        var r=service.registrar(usuario(jwt),datos);
        return respuesta(r.solicitudRepetida()?HttpStatus.OK:HttpStatus.CREATED,r);
    }
    @PutMapping(value="/{id}",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<IngresoResponse> actualizar(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@Valid @RequestBody IngresoRequest datos) {
        return respuesta(HttpStatus.OK,service.actualizar(usuario(jwt),id,datos));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@AuthenticationPrincipal Jwt jwt,@PathVariable long id) { service.eliminar(usuario(jwt),id); return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL,"no-store").build(); }
}
