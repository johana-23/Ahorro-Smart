package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record SaldoInicialResponse(long usuarioId, String nombreUsuario,
        BigDecimal montoInicialVigente, LocalDate fechaReferencia, BigDecimal saldoActual,
        LocalDateTime fechaHoraReferencia) {
    public record Ajuste(long id, long usuarioResponsableId, BigDecimal montoAnterior,
            BigDecimal montoNuevo, String motivo, LocalDateTime fechaAjuste) {}
    public record Historial(long usuarioId, List<Ajuste> ajustes) {}
    public record ConfirmacionAjuste(long usuarioId, Ajuste ajuste) {}
}
