package com.smartahorro.smart_ahorro_api.dto;

import java.time.LocalDateTime;

/** Hora local colombiana HH:mm; la última generación es gestionada por el servidor. */
public record PreferenciaRecordatorioResponse(long usuarioId, boolean configurada,
        boolean habilitado, String frecuencia, String horaPreferida,
        LocalDateTime fechaUltimaGeneracion) {
}
