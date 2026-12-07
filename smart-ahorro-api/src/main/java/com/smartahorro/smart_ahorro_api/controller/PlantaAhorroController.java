package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.service.PlantaAhorroService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/planta")
@CrossOrigin
public class PlantaAhorroController {

    private final PlantaAhorroService plantaAhorroService;

    public PlantaAhorroController(
            PlantaAhorroService plantaAhorroService
    ) {
        this.plantaAhorroService = plantaAhorroService;
    }

    @GetMapping("/{usuarioId}/estado")
    public ResponseEntity<Map<String, String>> obtenerEstado(
            @PathVariable Long usuarioId
    ) {
        String estado = plantaAhorroService.obtenerEstadoPlanta(usuarioId);

        return ResponseEntity.ok(Map.of("estado", estado));
    }
}