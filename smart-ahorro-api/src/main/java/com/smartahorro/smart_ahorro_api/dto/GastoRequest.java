package com.smartahorro.smart_ahorro_api.dto;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalTime;

/** En PUT se admite solo la hora para aclarar un registro histórico. */
public record GastoRequest(
    @Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String monto,
    LocalDate fechaGasto, LocalTime horaGasto,
    @Size(max = 200) String descripcion, @Pattern(regexp = "fijo|variable") String tipoGasto, @Positive Long categoriaId,
    @Pattern(regexp = "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}") String claveIdempotencia
) {}
