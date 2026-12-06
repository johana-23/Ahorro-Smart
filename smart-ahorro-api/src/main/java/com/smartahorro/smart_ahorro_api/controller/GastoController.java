package com.smartahorro.smart_ahorro_api.controller;
import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.service.GastoService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping(value="/api/v1/gastos",produces=MediaType.APPLICATION_JSON_VALUE)
public class GastoController {
    private final GastoService service;
    public GastoController(GastoService service) { this.service=service; }
    private long usuario(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    private <T> ResponseEntity<T> respuesta(HttpStatus estado,T cuerpo) { return ResponseEntity.status(estado).header(HttpHeaders.CACHE_CONTROL,"no-store").body(cuerpo); }
    @GetMapping
    public ResponseEntity<PaginaResponse<GastoResponse>> listar(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size) {
        return respuesta(HttpStatus.OK,service.listar(usuario(jwt),page,size));
    }
    @GetMapping("/{id}")
    public ResponseEntity<GastoResponse> consultar(@AuthenticationPrincipal Jwt jwt,@PathVariable long id) { return respuesta(HttpStatus.OK,service.consultar(usuario(jwt),id)); }
    @PostMapping(consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> registrar(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody GastoRequest datos) {
        var r=service.registrar(usuario(jwt),datos);
        return respuesta(r.solicitudRepetida()?HttpStatus.OK:HttpStatus.CREATED,r);
    }
    @PutMapping(value="/{id}",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GastoResponse> actualizar(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@Valid @RequestBody GastoRequest datos) {
        return respuesta(HttpStatus.OK,service.actualizar(usuario(jwt),id,datos));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@AuthenticationPrincipal Jwt jwt,@PathVariable long id) { service.eliminar(usuario(jwt),id); return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL,"no-store").build(); }
}
