package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PerfilRequest(
        @NotBlank @Size(min = 4, max = 100) String nombre,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal ingresosAproximados,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal gastosMensuales,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal compromisosMensuales) {
    public PerfilRequest {
        if (nombre != null) nombre = nombre.strip();
    }
}
