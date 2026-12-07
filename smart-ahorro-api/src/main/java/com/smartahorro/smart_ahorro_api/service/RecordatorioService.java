package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.ConfiguracionRecordatorioRequest;
import com.smartahorro.smart_ahorro_api.dto.ConfiguracionRecordatorioResponse;
import com.smartahorro.smart_ahorro_api.entity.ConfiguracionRecordatorio;
import com.smartahorro.smart_ahorro_api.repository.ConfiguracionRecordatorioRepository;
import com.smartahorro.smart_ahorro_api.service.NotificacionService.NuevaNotificacion;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RecordatorioService {

    public static final String TIPO_RECORDATORIO = "RECORDATORIO";
    private static final ZoneId ZONA_BOGOTA = ZoneId.of("America/Bogota");

    private final ConfiguracionRecordatorioRepository configuraciones;
    private final NotificacionService notificaciones;

    public RecordatorioService(ConfiguracionRecordatorioRepository configuraciones,
                               NotificacionService notificaciones) {
        this.configuraciones = configuraciones;
        this.notificaciones = notificaciones;
    }

    /** Sin configuración guardada, el usuario no recibe recordatorios (activo = false). */
    @Transactional(readOnly = true)
    public ConfiguracionRecordatorioResponse consultar(Long usuarioId) {
        validarUsuarioId(usuarioId);
        return configuraciones.findByUsuarioId(usuarioId)
                .map(RecordatorioService::aRespuesta)
                .orElse(new ConfiguracionRecordatorioResponse(false, "SEMANAL", 1, 1, 9));
    }

    @Transactional
    public ConfiguracionRecordatorioResponse guardar(Long usuarioId, ConfiguracionRecordatorioRequest r) {
        validarUsuarioId(usuarioId);
        if (r == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La configuración de recordatorio es obligatoria");
        }
        ConfiguracionRecordatorio c = configuraciones.findByUsuarioId(usuarioId)
                .orElseGet(() -> new ConfiguracionRecordatorio(usuarioId, r.activo(), r.frecuencia(),
                        r.diaSemana(), r.diaMes(), r.hora()));
        c.actualizar(r.activo(), r.frecuencia(), r.diaSemana(), r.diaMes(), r.hora());
        return aRespuesta(configuraciones.save(c));
    }

    /**
     * Genera los recordatorios que corresponden a "ahora" según la configuración vigente de cada usuario.
     * Se ejecuta cada hora. Un mismo periodo (día, semana o mes) nunca genera dos recordatorios.
     *
     * @return cuántos recordatorios nuevos se crearon.
     */
    @Transactional
    public int generarPendientes(LocalDateTime ahora) {
        LocalDateTime referencia = (ahora != null) ? ahora : LocalDateTime.now(ZONA_BOGOTA);
        int creados = 0;
        for (ConfiguracionRecordatorio c : configuraciones.findByActivoTrue()) {
            if (c.getUsuarioId() == null) {
                continue;
            }
            if (!ReglasRecordatorio.corresponde(c.isActivo(), c.getFrecuencia(), c.getDiaSemana(),
                    c.getDiaMes(), c.getHora(), referencia)) {
                continue;
            }
            long enCurso = configuraciones.contarMetasEnCurso(c.getUsuarioId());
            if (enCurso <= 0) {
                continue;
            }
            String periodo = ReglasRecordatorio.periodo(c.getFrecuencia(), referencia);
            boolean nueva = notificaciones.registrar(new NuevaNotificacion(
                    c.getUsuarioId(),
                    null,
                    TIPO_RECORDATORIO,
                    "RECORDATORIO:" + periodo,
                    "Recordatorio de ahorro",
                    "Tienes " + enCurso + " meta(s) en curso. ¡Registra tu próximo aporte!",
                    null,
                    null,
                    null));
            if (nueva) {
                creados++;
            }
        }
        return creados;
    }

    private static ConfiguracionRecordatorioResponse aRespuesta(ConfiguracionRecordatorio c) {
        return new ConfiguracionRecordatorioResponse(c.isActivo(), c.getFrecuencia(), c.getDiaSemana(),
                c.getDiaMes(), c.getHora());
    }

    private static void validarUsuarioId(Long usuarioId) {
        if (usuarioId == null || usuarioId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El identificador de usuario es obligatorio");
        }
    }
}