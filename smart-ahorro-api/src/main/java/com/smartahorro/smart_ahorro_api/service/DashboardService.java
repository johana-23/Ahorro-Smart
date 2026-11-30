
package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.DashboardResponse;
import com.smartahorro.smart_ahorro_api.entity.Gasto;
import com.smartahorro.smart_ahorro_api.entity.Ingreso;
import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.entity.Perfil;
import com.smartahorro.smart_ahorro_api.entity.PlantaAhorro;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.repository.GastoRepository;
import com.smartahorro.smart_ahorro_api.repository.IngresoRepository;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.NotificacionRepository;
import com.smartahorro.smart_ahorro_api.repository.PerfilRepository;
import com.smartahorro.smart_ahorro_api.repository.PlantaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class DashboardService {

    private final PerfilRepository perfilRepository;
    private final PlantaAhorroRepository plantaAhorroRepository;
    private final MetaAhorroRepository metaAhorroRepository;
    private final IngresoRepository ingresoRepository;
    private final GastoRepository gastoRepository;
    private final NotificacionRepository notificacionRepository;
    private final UserRepository userRepository;
    private final SemaforoFinancieroService semaforoService;
    private final RecomendacionService recomendacionService;

    public DashboardService(
            PerfilRepository perfilRepository,
            PlantaAhorroRepository plantaAhorroRepository,
            MetaAhorroRepository metaAhorroRepository,
            IngresoRepository ingresoRepository,
            GastoRepository gastoRepository,
            NotificacionRepository notificacionRepository,
            UserRepository userRepository,
            SemaforoFinancieroService semaforoService,
            RecomendacionService recomendacionService) {

        this.perfilRepository = perfilRepository;
        this.plantaAhorroRepository = plantaAhorroRepository;
        this.metaAhorroRepository = metaAhorroRepository;
        this.ingresoRepository = ingresoRepository;
        this.gastoRepository = gastoRepository;
        this.notificacionRepository = notificacionRepository;
        this.userRepository = userRepository;
        this.semaforoService = semaforoService;
        this.recomendacionService = recomendacionService;
    }

    @Transactional
    public DashboardResponse obtenerDashboard(Long usuarioId) {

        DashboardResponse respuesta = new DashboardResponse();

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

        BigDecimal ingresosAproximados = BigDecimal.ZERO;
        BigDecimal gastosMensuales = BigDecimal.ZERO;

        if (perfil != null) {

            ingresosAproximados =
                    valorSeguro(perfil.getIngresosAproximados());

            gastosMensuales =
                    valorSeguro(perfil.getGastosMensuales());

            perfilDTO.setIngresosAproximados(ingresosAproximados);
            perfilDTO.setGastosMensuales(gastosMensuales);
        }

        // Dinero de bolsillo según el perfil.
        BigDecimal dineroBolsillo = ingresosAproximados
                .subtract(gastosMensuales);

        // Todos los ingresos históricos del usuario.
        BigDecimal totalIngresos = ingresoRepository
                .findByUsuarioId(usuarioId)
                .stream()
                .map(Ingreso::getMonto)
                .map(this::valorSeguro)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Todos los gastos históricos del usuario.
        BigDecimal totalGastos = gastoRepository
                .findByUsuarioId(usuarioId)
                .stream()
                .map(Gasto::getMonto)
                .map(this::valorSeguro)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Misma fórmula del método getSaldoActualAttribute()
        // del modelo Perfil.php de Laravel.
        BigDecimal saldoActual = dineroBolsillo
                .add(totalIngresos)
                .subtract(totalGastos)
                .setScale(2, RoundingMode.HALF_UP);

        perfilDTO.setSaldoActual(saldoActual);

        respuesta.setPerfil(perfilDTO);

        // =====================================================
        // SEMÁFORO FINANCIERO
        // =====================================================

        var semaforoDatos = semaforoService.calcular(usuarioId);

        DashboardResponse.SemaforoDTO semaforoDTO =
                new DashboardResponse.SemaforoDTO();

        semaforoDTO.setColor(
                (String) semaforoDatos.get("color"));

        semaforoDTO.setMensaje(
                (String) semaforoDatos.get("mensaje"));

        respuesta.setSemaforo(semaforoDTO);

        // =====================================================
        // PLANTA DE AHORRO
        // =====================================================

        // Solo consulta la planta. Si no existe, utiliza
        // un estado predeterminado sin guardar en la base de datos.
        PlantaAhorro planta = plantaAhorroRepository
                .findByUsuarioId(usuarioId)
                .orElseGet(() -> new PlantaAhorro(usuarioId, null));

        DashboardResponse.PlantaDTO plantaDTO =
                new DashboardResponse.PlantaDTO();

        plantaDTO.setEmoji(planta.getEmoji());
        plantaDTO.setEstadoPlanta(planta.getEstadoPlanta());
        plantaDTO.setMensaje(planta.getMensaje());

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
                .findTop5ByUsuarioIdOrderByFechaIngresoDesc(usuarioId);

        for (Ingreso ingreso : ingresos) {

            DashboardResponse.MovimientoDTO dto =
                    new DashboardResponse.MovimientoDTO();

            dto.setTipo("Ingreso");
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
                .findTop5ByUsuarioIdOrderByFechaGastoDesc(usuarioId);

        for (Gasto gasto : gastos) {

            DashboardResponse.MovimientoDTO dto =
                    new DashboardResponse.MovimientoDTO();

            dto.setTipo("Gasto");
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
                )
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
                recomendacionService.generar(usuarioId)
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
