package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PerfilResponse(Long usuarioId, String nombreUsuario, String email,
        BigDecimal ingresosAproximados, BigDecimal gastosMensuales,
        BigDecimal dineroBolsilloEstimado, BigDecimal saldoActual,
        LocalDate fechaReferencia, BigDecimal compromisosMensuales,
        CapacidadAhorroResponse capacidadAhorro) {}
