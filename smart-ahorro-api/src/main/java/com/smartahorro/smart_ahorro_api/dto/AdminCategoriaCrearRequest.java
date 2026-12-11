package com.smartahorro.smart_ahorro_api.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;

public record AdminCategoriaCrearRequest(@NotBlank @Size(max=50) String nombre,
        @Size(max=200) String descripcion, @NotBlank @Size(max=255) String motivo) {
    @JsonAnySetter
    public void rechazarCampoDesconocido(String campo, Object valor) {
        throw new IllegalArgumentException("Campo no permitido");
    }
}
