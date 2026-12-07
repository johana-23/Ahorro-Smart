package com.smartahorro.smart_ahorro_api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** La elección de devolución es obligatoria, incluso si el saldo neto es cero. */
public record CancelarMetaRequest(
        @NotNull Boolean devolverAportes,
        @NotNull @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") String claveIdempotencia
) {}
