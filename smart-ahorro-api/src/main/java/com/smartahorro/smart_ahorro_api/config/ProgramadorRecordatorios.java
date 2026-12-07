package com.smartahorro.smart_ahorro_api.config;

import com.smartahorro.smart_ahorro_api.repository.PreferenciaRecordatorioRepository;
import com.smartahorro.smart_ahorro_api.service.AlertasAhorroService;
import com.smartahorro.smart_ahorro_api.service.GeneracionRecordatorioService;
import com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "smart-ahorro.recordatorios.programador.habilitado", havingValue = "true")
public class ProgramadorRecordatorios {
    private static final Logger LOG = LoggerFactory.getLogger(ProgramadorRecordatorios.class);
    private static final int LOTE = 100;
    private final PreferenciaRecordatorioRepository preferencias;
    private final GeneracionRecordatorioService recordatorios;
    private final AlertasAhorroService alertas;

    public ProgramadorRecordatorios(PreferenciaRecordatorioRepository preferencias,
            GeneracionRecordatorioService recordatorios, AlertasAhorroService alertas) {
        this.preferencias = preferencias;
        this.recordatorios = recordatorios;
        this.alertas = alertas;
    }

    // No envolver todo el lote en una transacción. Cada servicio confirma por usuario.
    @Scheduled(initialDelay = 10_000, fixedDelay = 60_000)
    public void procesar() {
        long cursor = 0;
        var hoy = MovimientoFinancieroService.ahora().toLocalDate();
        while (true) {
            var usuarios = preferencias.usuariosParaProcesar(cursor, hoy, LOTE);
            if (usuarios.isEmpty()) return;
            for (long usuario : usuarios) {
                try {
                    recordatorios.generar(usuario);
                } catch (RuntimeException e) {
                    LOG.warn("Recordatorio pendiente de reintento para usuario {}: {}", usuario, e.getClass().getSimpleName());
                }
                try {
                    alertas.evaluarIncumplimientos(usuario);
                } catch (RuntimeException e) {
                    LOG.warn("Alertas pendientes de reintento para usuario {}: {}", usuario, e.getClass().getSimpleName());
                }
                cursor = usuario;
            }
            if (usuarios.size() < LOTE) return;
        }
    }
}
