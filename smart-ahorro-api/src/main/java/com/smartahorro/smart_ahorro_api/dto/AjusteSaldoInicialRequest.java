package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.util.Locale;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AjusteSaldoInicialRequest(
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal montoNuevo,
        @NotBlank @Size(max = 255) String motivo,
        @NotBlank @Pattern(regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") String claveIdempotencia) {
    public AjusteSaldoInicialRequest {
        if (motivo != null) motivo = motivo.strip();
        if (claveIdempotencia != null) claveIdempotencia = claveIdempotencia.toLowerCase(Locale.ROOT);
    }
}
