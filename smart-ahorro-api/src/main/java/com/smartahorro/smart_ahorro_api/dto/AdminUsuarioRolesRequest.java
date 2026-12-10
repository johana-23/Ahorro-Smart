package com.smartahorro.smart_ahorro_api.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.util.List;

public record AdminUsuarioRolesRequest(@NotNull List<@NotNull @Positive Long> rolIds,
        @NotBlank @Size(max = 255) String motivo) {
    @JsonAnySetter
    public void rechazarCampoDesconocido(String campo, Object valor) {
        throw new IllegalArgumentException("Campo no permitido");
    }
}
