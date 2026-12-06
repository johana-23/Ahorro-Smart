package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartahorro.smart_ahorro_api.dto.DashboardResponse;
import com.smartahorro.smart_ahorro_api.entity.Gasto;
import com.smartahorro.smart_ahorro_api.entity.Ingreso;
import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.entity.Perfil;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository;
import com.smartahorro.smart_ahorro_api.repository.GastoRepository;
import com.smartahorro.smart_ahorro_api.repository.IngresoRepository;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.NotificacionRepository;
import com.smartahorro.smart_ahorro_api.repository.PerfilRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;

@Service
public class DashboardService {

    private final PerfilRepository perfilRepository;
    private final DashboardFinanzasRepository finanzas;
    private final SaldoDisponibleService saldoService;
    private final AnalisisFinancieroService analisisService;
    private final MetaAhorroRepository metaAhorroRepository;
    private final IngresoRepository ingresoRepository;
    private final GastoRepository gastoRepository;
    private final NotificacionRepository notificacionRepository;
    private final UserRepository userRepository;
    private final SemaforoFinancieroService semaforoService;
    private final RecomendacionService recomendacionService;

    public DashboardService(
            PerfilRepository perfilRepository,
            DashboardFinanzasRepository finanzas,
            SaldoDisponibleService saldoService,
            AnalisisFinancieroService analisisService,
            MetaAhorroRepository metaAhorroRepository,
            IngresoRepository ingresoRepository,
            GastoRepository gastoRepository,
            NotificacionRepository notificacionRepository,
            UserRepository userRepository,
            SemaforoFinancieroService semaforoService,
            RecomendacionService recomendacionService) {

        this.perfilRepository = perfilRepository;
        this.finanzas = finanzas;
        this.saldoService = saldoService;
        this.analisisService = analisisService;
        this.metaAhorroRepository = metaAhorroRepository;
        this.ingresoRepository = ingresoRepository;
        this.gastoRepository = gastoRepository;
        this.notificacionRepository = notificacionRepository;
        this.userRepository = userRepository;
        this.semaforoService = semaforoService;
        this.recomendacionService = recomendacionService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse obtenerDashboard(Long usuarioId) {

        DashboardResponse respuesta = new DashboardResponse();
        LocalDateTime ahora = MovimientoFinancieroService.ahora();
        LocalDate hoy = ahora.toLocalDate();

        // =====================================================
        // NOMBRE DEL USUARIO
        // =====================================================

        User usuario = userRepository.findById(usuarioId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "No se encontró el usuario autenticado."
                        )
                );

        respuesta.setNombreUsuario(usuario.getName());

        // =====================================================
        // PERFIL Y SALDO ACTUAL
        // =====================================================

        Perfil perfil = perfilRepository.findByUsuarioId(usuarioId)
                .orElse(null);

        DashboardResponse.PerfilDTO perfilDTO =
                new DashboardResponse.PerfilDTO();

        if (perfil != null) {
            perfilDTO.setIngresosAproximados(perfil.getIngresosAproximados());
            perfilDTO.setGastosMensuales(perfil.getGastosMensuales());
            perfilDTO.setDineroBolsilloEstimado(perfil.getDineroBolsilloEstimado());
        }
        var saldo = saldoService.calcular(usuarioId, ahora);
        perfilDTO.setSaldoActual(saldo.monto());
        perfilDTO.setFechaReferencia(saldo.fechaReferencia());
        BigDecimal reserva = finanzas.reserva(usuarioId);
        perfilDTO.setAhorroReservado(reserva);
        var analisis = analisisService.generar(usuarioId, ahora);
        respuesta.setAnalisis(analisis);

        respuesta.setPerfil(perfilDTO);

        // =====================================================
        // SEMÁFORO FINANCIERO
        // =====================================================

        var semaforoDatos = semaforoService.calcular(usuarioId, hoy, reserva);

        DashboardResponse.SemaforoDTO semaforoDTO =
                new DashboardResponse.SemaforoDTO();

        semaforoDTO.setColor(
                (String) semaforoDatos.get("color"));

        semaforoDTO.setMensaje(
                (String) semaforoDatos.get("mensaje"));

        semaforoDTO.setInicio((String) semaforoDatos.get("inicio"));
        semaforoDTO.setFin((String) semaforoDatos.get("fin"));
        respuesta.setSemaforo(semaforoDTO);

        // =====================================================
        // PLANTA DE AHORRO
        // =====================================================

        String estado = ReglasDashboard.planta(finanzas.metasActivas(usuarioId) > 0,
                finanzas.ultimoAporte(usuarioId, ahora).orElse(null), ahora);
        DashboardResponse.PlantaDTO plantaDTO = new DashboardResponse.PlantaDTO();
        plantaDTO.setEstadoPlanta(estado);
        plantaDTO.setEmoji(switch (estado) { case "floreciendo" -> "🌱"; case "marchitandose" -> "🥀"; case "necesita_agua" -> "🍂"; default -> "🪴"; });
        plantaDTO.setMensaje(switch (estado) {
            case "sin_metas" -> "Crea una meta de ahorro para comenzar a cuidar tu planta.";
            case "sin_aportes" -> "Registra tu primer aporte nuevo a una meta activa.";
            case "floreciendo" -> "¡Tu planta está floreciendo! Sigue así.";
            case "marchitandose" -> "Tu planta se está marchitando, hazle un aporte.";
            default -> "Tu planta necesita agua — cuídala hoy.";
        });

        respuesta.setPlanta(plantaDTO);

        // =====================================================
        // METAS ACTIVAS
        // =====================================================

        List<MetaAhorro> metas = metaAhorroRepository
                .findTop3ByUsuarioIdAndEstadoMetaOrderByIdDesc(
                        usuarioId,
                        "en_progreso"
                );

        List<DashboardResponse.MetaDTO> metasDTO =
                new ArrayList<>();

        for (MetaAhorro meta : metas) {

            DashboardResponse.MetaDTO dto =
                    new DashboardResponse.MetaDTO();

            dto.setId(meta.getId());
            dto.setNombreMeta(meta.getNombreMeta());

            dto.setMontoActual(
                    valorSeguro(meta.getMontoActual()));

            dto.setMontoObjetivo(
                    valorSeguro(meta.getMontoObjetivo()));

            dto.setProgreso(meta.getProgreso());
            dto.setEstadoMeta(meta.getEstadoMeta());

            metasDTO.add(dto);
        }

        respuesta.setMetas(metasDTO);

        // =====================================================
        // MOVIMIENTOS RECIENTES
        // =====================================================

        List<DashboardResponse.MovimientoDTO> movimientos =
                new ArrayList<>();

        List<Ingreso> ingresos = ingresoRepository
                .recientes(usuarioId, ahora);

        for (Ingreso ingreso : ingresos) {

            DashboardResponse.MovimientoDTO dto =
                    new DashboardResponse.MovimientoDTO();

            dto.setTipo("Ingreso");
            dto.setHora(ingreso.getHoraIngreso());
            dto.setDescripcion(ingreso.getDescripcion());

            dto.setMonto(valorSeguro(ingreso.getMonto()));

            dto.setFecha(
                    ingreso.getFechaIngreso() != null
                            ? ingreso.getFechaIngreso().toString()
                            : ""
            );

            movimientos.add(dto);
        }

        List<Gasto> gastos = gastoRepository
                .recientes(usuarioId, ahora);

        for (Gasto gasto : gastos) {

            DashboardResponse.MovimientoDTO dto =
                    new DashboardResponse.MovimientoDTO();

            dto.setTipo("Gasto");
            dto.setHora(gasto.getHoraGasto());
            dto.setDescripcion(gasto.getDescripcion());

            dto.setMonto(valorSeguro(gasto.getMonto()));

            dto.setFecha(
                    gasto.getFechaGasto() != null
                            ? gasto.getFechaGasto().toString()
                            : ""
            );

            movimientos.add(dto);
        }

        // Se combinan ingresos y gastos y se conservan
        // los cinco movimientos más recientes.
        movimientos.sort(
                Comparator.comparing(
                        DashboardResponse.MovimientoDTO::getFecha,
                        Comparator.reverseOrder()
                ).thenComparing(DashboardResponse.MovimientoDTO::getHora, Comparator.nullsLast(Comparator.reverseOrder()))
        );

        respuesta.setMovimientos(
                movimientos.stream()
                        .limit(5)
                        .toList()
        );

        // =====================================================
        // RECOMENDACIÓN
        // =====================================================

        respuesta.setRecomendacion(
                recomendacionService.generar(analisis)
        );

        // =====================================================
        // NOTIFICACIONES NO LEÍDAS
        // =====================================================

        respuesta.setNotificacionesNuevas(
                notificacionRepository.countByUsuarioIdAndEstado(
                        usuarioId,
                        "no_leida"
                )
        );

        return respuesta;
    }

    /**
     * Evita valores null en los cálculos financieros.
     */
    private BigDecimal valorSeguro(BigDecimal valor) {
        return valor != null
                ? valor
                : BigDecimal.ZERO;
    }
}
