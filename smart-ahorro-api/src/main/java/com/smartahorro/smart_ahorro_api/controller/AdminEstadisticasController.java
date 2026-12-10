package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.AdminEstadisticasResponse;
import com.smartahorro.smart_ahorro_api.service.AdminEstadisticasService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/admin/estadisticas", produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminEstadisticasController {
    private final AdminEstadisticasService servicio;

    public AdminEstadisticasController(AdminEstadisticasService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public ResponseEntity<AdminEstadisticasResponse> consultar() {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(servicio.consultar());
    }
}
