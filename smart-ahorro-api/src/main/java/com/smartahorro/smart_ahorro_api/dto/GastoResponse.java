package com.smartahorro.smart_ahorro_api.dto;
import java.time.LocalDate;
import java.time.LocalTime;
public record GastoResponse(long usuarioId, long id, String monto, LocalDate fechaGasto,
    LocalTime horaGasto, String descripcion, String tipoGasto, Long categoriaId, String categoriaNombre) {}
