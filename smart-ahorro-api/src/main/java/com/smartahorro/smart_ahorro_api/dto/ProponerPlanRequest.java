package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ProponerPlanRequest(@NotNull Frecuencia frecuencia,
        @Pattern(regexp = "[0-9]{1,10}(\\.[0-9]{1,2})?") String montoAporte) {}
