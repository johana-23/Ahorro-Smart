package com.smartahorro.smart_ahorro_api.dto;

import jakarta.validation.constraints.*;

/** Aporte libre o asociado a una cuota. El backend asigna la fecha efectiva; no acepta saldo ni estado del cliente. */
public record RegistrarAporteRequest(
        @NotNull @Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String monto,
        @Size(max = 200) String descripcion,
        @NotNull @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") String claveIdempotencia,
        @Positive Long cuotaId
) {
    public RegistrarAporteRequest(String monto, String descripcion, String claveIdempotencia) {
        this(monto, descripcion, claveIdempotencia, null);
    }
}
