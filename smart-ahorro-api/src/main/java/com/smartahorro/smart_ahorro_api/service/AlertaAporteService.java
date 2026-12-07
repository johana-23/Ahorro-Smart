
package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.AporteProgramado;
import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.entity.Notificacion;
import com.smartahorro.smart_ahorro_api.entity.PlanAhorro;
import com.smartahorro.smart_ahorro_api.repository.AporteMetaRepository;
import com.smartahorro.smart_ahorro_api.repository.AporteProgramadoRepository;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.NotificacionRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AlertaAporteService {

    private final PlanAhorroRepository planRepository;
    private final AporteProgramadoRepository aporteProgramadoRepository;
    private final AporteMetaRepository aporteMetaRepository;
    private final MetaAhorroRepository metaRepository;
    private final NotificacionRepository notificacionRepository;

    public AlertaAporteService(
            PlanAhorroRepository planRepository,
            AporteProgramadoRepository aporteProgramadoRepository,
            AporteMetaRepository aporteMetaRepository,
            MetaAhorroRepository metaRepository,
            NotificacionRepository notificacionRepository
    ) {
        this.planRepository = planRepository;
        this.aporteProgramadoRepository = aporteProgramadoRepository;
        this.aporteMetaRepository = aporteMetaRepository;
        this.metaRepository = metaRepository;
        this.notificacionRepository = notificacionRepository;
    }

    @Transactional
    public void verificarAportesVencidos() {

        List<AporteProgramado> aportes = aporteProgramadoRepository
                .findByFechaProgramadaLessThanEqualAndEstadoIn(
                        LocalDate.now(),
                        List.of("pendiente", "parcial")
                );

        for (AporteProgramado aporte : aportes) {

            PlanAhorro plan = planRepository
                    .findById(aporte.getPlanAhorroId())
                    .orElse(null);

            if (plan == null || !"activo".equals(plan.getEstadoPlan())) {
                continue;
            }

            MetaAhorro meta = metaRepository
                    .findById(plan.getMetaAhorroId())
                    .orElse(null);

            if (meta == null || !"en_progreso".equals(meta.getEstadoMeta())) {
                continue;
            }

            BigDecimal esperado = aporte.getMontoEsperado();

            BigDecimal registrado = aporteMetaRepository
                    .sumarAportesNormales(aporte.getId());

            if (registrado == null) {
                registrado = BigDecimal.ZERO;
            }

            BigDecimal pendiente = esperado.subtract(registrado)
                    .max(BigDecimal.ZERO);

            if (pendiente.compareTo(BigDecimal.ZERO) == 0) {
                aporte.setEstado("cumplido");
                aporteProgramadoRepository.save(aporte);
                continue;
            }

            if (registrado.compareTo(BigDecimal.ZERO) > 0) {
                aporte.setEstado("parcial");
            } else {
                aporte.setEstado("vencido");
            }

            aporteProgramadoRepository.save(aporte);

            generarAlerta(
                    meta.getUsuarioId(),
                    aporte.getId(),
                    meta.getNombreMeta(),
                    esperado,
                    registrado,
                    pendiente
            );
        }
    }

    private void generarAlerta(
            Long usuarioId,
            Long aporteId,
            String nombreMeta,
            BigDecimal esperado,
            BigDecimal registrado,
            BigDecimal pendiente
    ) {

        String clave = "aporte-programado-" + aporteId;

        boolean existe = notificacionRepository
                .existsByUsuarioIdAndClaveDeduplicacion(usuarioId, clave);

        if (existe) {
            return;
        }

        String mensaje = "Aporte pendiente para la meta "
                + nombreMeta
                + ". Esperado: $" + esperado.toPlainString()
                + ", registrado: $" + registrado.toPlainString()
                + ", pendiente: $" + pendiente.toPlainString() + ".";

        Notificacion notificacion = new Notificacion(
                mensaje,
                "alerta",
                LocalDateTime.now(),
                "no_leida",
                usuarioId,
                clave
        );

        notificacionRepository.save(notificacion);
    }
}
