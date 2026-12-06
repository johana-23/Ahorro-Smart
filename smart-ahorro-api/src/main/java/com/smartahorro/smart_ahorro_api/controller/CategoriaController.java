package com.smartahorro.smart_ahorro_api.controller;
import com.smartahorro.smart_ahorro_api.dto.CategoriaResponse;
import com.smartahorro.smart_ahorro_api.service.CategoriaService;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.util.List;
@RestController
@RequestMapping(value="/api/v1/categorias",produces=MediaType.APPLICATION_JSON_VALUE)
public class CategoriaController {
    private final CategoriaService service;
    public CategoriaController(CategoriaService service) { this.service=service; }
    @GetMapping public ResponseEntity<List<CategoriaResponse>> listar() {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL,"no-store").body(service.listar());
    }
}