package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import jakarta.validation.constraints.*;

/** Confirma un aporte elegido, no una transferencia de dinero. */
public record ConfirmarPlanRequest(
        @NotNull Frecuencia frecuencia,
        @NotNull @Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String montoAporte,
        @Positive Long planAnteriorId,
        @Pattern(regexp = "pausado|finalizado") String estadoAnterior,
        @NotNull Boolean aceptaAdvertencias,
        @NotNull @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") String claveIdempotencia
) {}
