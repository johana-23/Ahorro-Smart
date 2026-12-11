package com.smartahorro.smart_ahorro_api.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminUsuarioEstadoRequest(@NotNull Boolean activo,
        @NotBlank @Size(max = 255) String motivo) {
    public AdminUsuarioEstadoRequest {
        if (motivo != null) motivo = motivo.strip();
    }

    @JsonAnySetter
    public void rechazarCampoDesconocido(String campo, Object valor) {
        throw new IllegalArgumentException("Campo de estado no permitido");
    }
}
