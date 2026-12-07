package com.smartahorro.smart_ahorro_api.dto;

import jakarta.validation.constraints.*;

/** montoInicial y claveIdempotencia solo corresponden a la creación. */
public record MetaAhorroRequest(
        @NotBlank @Size(max = 100) String nombreMeta,
        @NotNull @Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String montoObjetivo,
        @NotNull @Min(1) @Max(120) Integer plazoMeses,
        @Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String montoInicial,
        @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") String claveIdempotencia
) {}
