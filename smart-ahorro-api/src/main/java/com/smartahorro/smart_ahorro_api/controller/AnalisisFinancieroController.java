package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.ResumenAnalisisResponse;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.service.ResumenFinancieroService;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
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

/** Consulta autenticada del análisis local. No persiste ni solicita recomendaciones de IA. */
@RestController
@RequestMapping(value = "/api/v1/analisis-financiero", produces = MediaType.APPLICATION_JSON_VALUE)
public class AnalisisFinancieroController {
    private final ResumenFinancieroService resumen;

    public AnalisisFinancieroController(ResumenFinancieroService resumen) {
        this.resumen = resumen;
    }

    @GetMapping
    public ResponseEntity<ResumenAnalisisResponse> consultar(@AuthenticationPrincipal Jwt jwt,
            @RequestParam MultiValueMap<String, String> parametros) {
        // El sujeto validado por Spring Security es la única fuente de identidad.
        long usuarioId = Long.parseLong(jwt.getSubject());
        LocalDate inicio = fecha(parametros.get("inicio"));
        LocalDate fin = fecha(parametros.get("fin"));
        if ((inicio == null) != (fin == null)) {
            throw MovimientoException.invalido("Indica ambas fechas o ninguna para consultar el mes actual.");
        }
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(resumen.consultar(usuarioId, inicio, fin));
    }

    private LocalDate fecha(List<String> valores) {
        if (valores == null) return null;
        if (valores.size() != 1 || !valores.getFirst().matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw MovimientoException.invalido("Cada fecha debe indicarse una sola vez, en formato AAAA-MM-DD.");
        }
        try {
            return LocalDate.parse(valores.getFirst());
        } catch (DateTimeParseException ex) {
            throw MovimientoException.invalido("La fecha indicada no es válida.");
        }
    }
}
