package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroResponse;
import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.MovimientoConfirmacionResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import com.smartahorro.smart_ahorro_api.dto.PaginaResponse;
import com.smartahorro.smart_ahorro_api.service.MetaAhorroService;
import com.smartahorro.smart_ahorro_api.service.ImagenMetaService;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/metas", produces = MediaType.APPLICATION_JSON_VALUE)
public class MetaAhorroController {
    private final MetaAhorroService service;

    private final ImagenMetaService imagenes;

    public MetaAhorroController(MetaAhorroService service, ImagenMetaService imagenes) {
        this.service = service;
        this.imagenes = imagenes;
    }

    @GetMapping
    public ResponseEntity<PaginaResponse<MetaAhorroResponse>> listar(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.listar(Long.parseLong(jwt.getSubject()), page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MetaAhorroResponse> consultar(
            @AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.consultar(Long.parseLong(jwt.getSubject()), id));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MovimientoConfirmacionResponse> registrar(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody MetaAhorroRequest datos) {
        var resultado = service.registrar(Long.parseLong(jwt.getSubject()), datos);
        return ResponseEntity.status(resultado.solicitudRepetida() ? HttpStatus.OK : HttpStatus.CREATED)
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(resultado);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MetaAhorroResponse> actualizar(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long id, @Valid @RequestBody MetaAhorroRequest datos) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.actualizar(Long.parseLong(jwt.getSubject()), id, datos));
    }
    @PostMapping(value = "/{id}/imagen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> guardarImagen(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long id, @RequestParam("imagen") MultipartFile imagen) {
        imagenes.guardar(Long.parseLong(jwt.getSubject()), id, imagen);
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    @GetMapping(value = "/{id}/imagen", produces = {"image/jpeg", "image/png", "image/webp"})
    public ResponseEntity<byte[]> consultarImagen(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        var imagen = imagenes.consultar(Long.parseLong(jwt.getSubject()), id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(imagen.tipoContenido()))
                .contentLength(imagen.contenido().length)
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"meta-" + id + "." + imagen.extension() + "\"")
                .body(imagen.contenido());
    }
}
