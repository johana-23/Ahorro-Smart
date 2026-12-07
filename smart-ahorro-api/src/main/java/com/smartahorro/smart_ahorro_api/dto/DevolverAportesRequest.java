package com.smartahorro.smart_ahorro_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Devuelve los aportes nuevos netos retenidos; el importe lo determina el servidor. */
public record DevolverAportesRequest(
        @NotBlank @Size(max = 255) String motivo,
        @NotNull @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") String claveIdempotencia
) {}
