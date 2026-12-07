package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** Hasta tres alternativas temporales. El plazo parte del inicio original de la meta. */
public record SimularMetaRequest(@NotNull @Size(max = 3) List<@NotNull @Valid Escenario> escenarios) {
    public record Escenario(@Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String montoObjetivo,
            @Min(1) @Max(120) Integer plazoMeses, @NotNull Frecuencia frecuencia,
            @NotNull @Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String montoAporte) {}
}
