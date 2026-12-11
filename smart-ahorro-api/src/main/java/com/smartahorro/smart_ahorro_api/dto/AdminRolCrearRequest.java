package com.smartahorro.smart_ahorro_api.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.*;
import java.util.List;

public record AdminRolCrearRequest(@NotBlank @Size(max = 50) @Pattern(regexp = "[A-Z][A-Z0-9_]*") String codigo,
        @NotBlank @Size(max = 100) String nombre, @Size(max = 255) String descripcion,
        @NotBlank @Size(max = 255) String motivo) {
    @JsonAnySetter
    public void rechazarCampoDesconocido(String campo, Object valor) {
        throw new IllegalArgumentException("Campo no permitido");
    }
}
