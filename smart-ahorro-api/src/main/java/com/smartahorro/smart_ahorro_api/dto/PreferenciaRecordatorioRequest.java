package com.smartahorro.smart_ahorro_api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record PreferenciaRecordatorioRequest(
        @NotNull Boolean habilitado,
        @NotNull @Pattern(regexp = "diaria|semanal|mensual") String frecuencia,
        @NotNull @Pattern(regexp = "(?:[01][0-9]|2[0-3]):[0-5][0-9]") String horaPreferida) {
}
