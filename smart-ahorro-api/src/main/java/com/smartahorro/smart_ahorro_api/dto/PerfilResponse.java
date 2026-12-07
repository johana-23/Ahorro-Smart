package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PerfilResponse(Long usuarioId, String nombreUsuario, String email,
        BigDecimal ingresosAproximados, BigDecimal gastosMensuales,
        BigDecimal dineroBolsilloEstimado, BigDecimal saldoActual,
        LocalDateTime fechaReferencia) {}