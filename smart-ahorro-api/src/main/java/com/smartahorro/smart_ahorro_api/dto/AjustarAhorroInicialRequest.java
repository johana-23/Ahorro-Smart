package com.smartahorro.smart_ahorro_api.dto;

import jakarta.validation.constraints.*;

/** Corrección por importe positivo, sin reemplazar el movimiento original. */
public record AjustarAhorroInicialRequest(
        @NotNull @Pattern(regexp = "aumento|disminucion") String operacion,
        @NotNull @Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String monto,
        @NotBlank @Size(max = 255) String motivo,
        @NotNull @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") String claveIdempotencia
) {}
