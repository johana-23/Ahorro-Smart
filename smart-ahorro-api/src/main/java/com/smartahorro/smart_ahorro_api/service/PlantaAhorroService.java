package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.repository.AporteMetaRepository;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PlantaAhorroService {

    private final AporteMetaRepository aporteMetaRepository;
    private final MetaAhorroRepository metaAhorroRepository;

    public PlantaAhorroService(
            AporteMetaRepository aporteMetaRepository,
            MetaAhorroRepository metaAhorroRepository
    ) {
        this.aporteMetaRepository = aporteMetaRepository;
        this.metaAhorroRepository = metaAhorroRepository;
    }

    public String obtenerEstadoPlanta(Long usuarioId) {

        List<MetaAhorro> metas =
                metaAhorroRepository.findByUsuarioId(usuarioId);

        List<MetaAhorro> metasActivas = metas.stream()
                .filter(meta -> "en_progreso".equals(meta.getEstadoMeta()))
                .toList();

        if (metasActivas.isEmpty()) {
            return "sin_metas";
        }

        LocalDateTime ultimoAporte = null;

        for (MetaAhorro meta : metasActivas) {

            LocalDateTime fechaAporte = aporteMetaRepository
                    .buscarUltimoAporteNormal(meta.getId())
                    .orElse(null);

            if (fechaAporte != null &&
                    (ultimoAporte == null || fechaAporte.isAfter(ultimoAporte))) {
                ultimoAporte = fechaAporte;
            }
        }

        if (ultimoAporte == null) {
            return "necesita_agua";
        }

        long horas = Duration.between(
                ultimoAporte,
                LocalDateTime.now()
        ).toHours();

        if (horas < 48) {
            return "floreciendo";
        }

        if (horas < 72) {
            return "marchitandose";
        }

        return "necesita_agua";
    }
}