package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;

public record CapacidadAhorroResponse(BigDecimal capacidadMensual, Estado estado) {
    public enum Estado { INCOMPLETA, POSITIVA, CERO, NEGATIVA }
}
