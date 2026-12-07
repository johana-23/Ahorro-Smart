package com.smartahorro.smart_ahorro_api.dto;

public record ConfiguracionRecordatorioResponse(boolean activo, String frecuencia, int diaSemana,
        int diaMes, int hora) {}
