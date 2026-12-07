package com.smartahorro.smart_ahorro_api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ConfiguracionRecordatorioRequest(
        @NotNull Boolean activo,
        @NotNull @Pattern(regexp = "DIARIA|SEMANAL|MENSUAL") String frecuencia,
        @NotNull @Min(1) @Max(7) Integer diaSemana,
        @NotNull @Min(1) @Max(28) Integer diaMes,
        @NotNull @Min(0) @Max(23) Integer hora) {}
