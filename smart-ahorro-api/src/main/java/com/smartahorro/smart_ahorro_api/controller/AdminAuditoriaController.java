package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.AdminAuditoriaResponse;
import com.smartahorro.smart_ahorro_api.dto.PaginaAdministrativa;
import com.smartahorro.smart_ahorro_api.service.AdminAuditoriaService;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/admin/auditoria", produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminAuditoriaController {
    private final AdminAuditoriaService auditoria;

    public AdminAuditoriaController(AdminAuditoriaService auditoria) {
        this.auditoria = auditoria;
    }

    @GetMapping
    public ResponseEntity<PaginaAdministrativa<AdminAuditoriaResponse>> listar(
            @RequestParam(required = false) Long actorId,
            @RequestParam(defaultValue = "") String accion,
            @RequestParam(defaultValue = "") String objetivoTipo,
            @RequestParam(required = false) Long objetivoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime hasta,
            @RequestParam(defaultValue = "") String resultado,
            @RequestParam(defaultValue = "1") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(auditoria.listar(actorId, accion, objetivoTipo, objetivoId, utc(desde), utc(hasta), resultado, pagina, tamano));
    }

    private static LocalDateTime utc(OffsetDateTime fecha) {
        return fecha == null ? null : fecha.withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }
}
