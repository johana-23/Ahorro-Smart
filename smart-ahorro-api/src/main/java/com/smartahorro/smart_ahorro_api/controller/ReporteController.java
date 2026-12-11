package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.ReporteResponse;
import com.smartahorro.smart_ahorro_api.service.ReporteFinancieroService;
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
@RequestMapping(value = "/api/v1/reportes", produces = MediaType.APPLICATION_JSON_VALUE)
public class ReporteController {
    private final ReporteFinancieroService reportes;

    public ReporteController(ReporteFinancieroService reportes) { this.reportes = reportes; }

    @GetMapping
    public ResponseEntity<ReporteResponse> consultar(@AuthenticationPrincipal Jwt jwt,
            @RequestParam MultiValueMap<String, String> parametros) {
        var consulta = new ParametrosConsultaFinanciera(parametros, ParametrosConsultaFinanciera.permitidos(false));
        var periodo = consulta.periodo();
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(reportes.consultarFiltrado(Long.parseLong(jwt.getSubject()), periodo.inicio(), periodo.fin(), consulta.filtro()));
    }
    @GetMapping("/exportacion")
    public ResponseEntity<ReporteFinancieroService.Exportacion> exportar(@AuthenticationPrincipal Jwt jwt,
            @RequestParam MultiValueMap<String, String> parametros) {
        var consulta = new ParametrosConsultaFinanciera(parametros, ParametrosConsultaFinanciera.permitidos(false));
        var periodo = consulta.periodo();
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(reportes.exportar(Long.parseLong(jwt.getSubject()), periodo.inicio(), periodo.fin(), consulta.filtro()));
    }
}
