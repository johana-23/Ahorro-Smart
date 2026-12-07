package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.HistorialResponse;
import com.smartahorro.smart_ahorro_api.service.HistorialFinancieroService;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/historial", produces = MediaType.APPLICATION_JSON_VALUE)
public class HistorialController {
    private final HistorialFinancieroService historial;

    public HistorialController(HistorialFinancieroService historial) { this.historial = historial; }

    @GetMapping
    public ResponseEntity<HistorialResponse> consultar(@AuthenticationPrincipal Jwt jwt,
            @RequestParam MultiValueMap<String, String> parametros) {
        var consulta = new ParametrosConsultaFinanciera(parametros,
                Set.of("inicio", "fin", "tipo", "categoriaId", "sinClasificar", "pagina", "tamano"));
        var periodo = consulta.periodo();
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(historial.consultar(Long.parseLong(jwt.getSubject()), periodo.inicio(), periodo.fin(),
                        consulta.filtro(), consulta.entero("pagina", 1, Integer.MAX_VALUE),
                        consulta.entero("tamano", 20, 50)));
    }
    @GetMapping("/exportacion")
    public ResponseEntity<HistorialResponse> exportar(@AuthenticationPrincipal Jwt jwt,
            @RequestParam MultiValueMap<String, String> parametros) {
        var consulta = new ParametrosConsultaFinanciera(parametros,
                Set.of("inicio", "fin", "tipo", "categoriaId", "sinClasificar"));
        var periodo = consulta.periodo();
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(historial.exportar(Long.parseLong(jwt.getSubject()), periodo.inicio(), periodo.fin(), consulta.filtro()));
    }
}
