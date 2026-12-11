package com.smartahorro.smart_ahorro_api.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CuentaPerfilRequest(@NotBlank @Size(min = 4, max = 100) String nombre) {
    public CuentaPerfilRequest {
        if (nombre != null) nombre = nombre.strip();
    }

    @JsonAnySetter
    public void rechazarCampoDesconocido(String campo, Object valor) {
        throw new IllegalArgumentException("Campo de perfil personal no permitido");
    }
}
