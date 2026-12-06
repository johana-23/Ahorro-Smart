package com.smartahorro.smart_ahorro_api.dto;
import java.time.LocalDate;
import java.time.LocalTime;
public record IngresoResponse(long usuarioId, long id, String monto, LocalDate fechaIngreso,
    LocalTime horaIngreso, String descripcion, String origenIngreso) {}
