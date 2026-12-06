package com.smartahorro.smart_ahorro_api.dto;
public record MovimientoConfirmacionResponse(long usuarioId, long movimientoId, String tipo,
    boolean confirmado, boolean solicitudRepetida) {}
