package com.smartahorro.smart_ahorro_api.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Requiere @EnableScheduling en SmartAhorroApiApplication. Corre al inicio de cada hora (hora de Bogotá). */
@Component
public class RecordatorioScheduler {

    private final RecordatorioService recordatorios;

    public RecordatorioScheduler(RecordatorioService recordatorios) {
        this.recordatorios = recordatorios;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "America/Bogota")
    public void generarRecordatorios() {
        recordatorios.generarPendientes(LocalDateTime.now(ZoneId.of("America/Bogota")));
    }
}
