package com.smartahorro.smart_ahorro_api.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AlertaAporteScheduler {

    private final AlertaAporteService alertaAporteService;

    public AlertaAporteScheduler(
            AlertaAporteService alertaAporteService
    ) {
        this.alertaAporteService = alertaAporteService;
    }

    @Scheduled(cron = "0 0 * * * *")
    public void revisarAportesVencidos() {
        alertaAporteService.verificarAportesVencidos();
    }
}