package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse;
import com.smartahorro.smart_ahorro_api.dto.ViabilidadPlanResponse.Estado;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.PerfilRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository.Compromiso;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ViabilidadPlanServiceTests {
    private final CalendarioAhorroService calendario = new CalendarioAhorroService();
    private final MetaAhorroRepository metas = mock(MetaAhorroRepository.class);
    private final PerfilRepository perfiles = mock(PerfilRepository.class);
    private final PlanAhorroRepository planes = mock(PlanAhorroRepository.class);
    private final ViabilidadPlanService servicio = new ViabilidadPlanService(metas, perfiles, planes,
            new CapacidadAhorroService(), calendario);

    private BigDecimal dinero(String v) { return new BigDecimal(v).setScale(2); }
    private LocalDate fecha(String v) { return LocalDate.parse(v); }
    private CapacidadAhorroResponse capacidad(String v) {
        if (v == null) return new CapacidadAhorroResponse(null, CapacidadAhorroResponse.Estado.INCOMPLETA);
        var monto = dinero(v);
        return new CapacidadAhorroResponse(monto, switch(monto.signum()) {
            case 1 -> CapacidadAhorroResponse.Estado.POSITIVA;
            case -1 -> CapacidadAhorroResponse.Estado.NEGATIVA;
            default -> CapacidadAhorroResponse.Estado.CERO;
        });
    }
    private CalendarioAhorroService.Calendario semanal() {
        return calendario.calcular(dinero("500"), fecha("2027-01-01"), fecha("2027-01-31"), Frecuencia.semanal, null);
    }

    @Test void cincoVencimientosDelMismoMesNoSePromedian() {
        var r = servicio.evaluar(1, capacidad("400"), semanal(), null, List.of());
        assertEquals(dinero("100"), r.requerido().aporteRequerido());
        assertEquals(Estado.NO_VIABLE, r.viabilidadRequerido());
        assertEquals(dinero("80"), r.aporteSugerido());
        assertEquals(dinero("100"), r.sugerido().faltanteAlVencimiento());
    }
    @Test void compromisosOtrosPlanesReducenCapacidad() {
        var r = servicio.evaluar(1, capacidad("500"), semanal(), dinero("50"),
                List.of(new Compromiso(fecha("2027-01-15"), dinero("200"))));
        assertEquals(dinero("60"), r.aporteSugerido());
        assertEquals(Estado.NO_VIABLE, r.viabilidadRequerido());
        assertEquals(Estado.VIABLE, r.viabilidadElegido());
        assertFalse(r.elegido().cubreObjetivo());
    }
    @Test void vencidosSeConsideranEnMesDeEvaluacionUnaVez() {
        var c = calendario.calcular(dinero("300"), fecha("2027-01-01"), fecha("2027-03-01"), Frecuencia.mensual, null);
        var r = servicio.evaluar(1, capacidad("200"), c, null,
                List.of(new Compromiso(fecha("2026-12-10"), dinero("70"))));
        assertEquals(dinero("70"), r.compromisosVencidosOtrosPlanes());
        assertEquals(dinero("70"), r.meses().get(0).otrosPlanes());
        assertEquals(dinero("0"), r.meses().get(1).otrosPlanes());
        assertEquals(Estado.VIABLE, r.viabilidadRequerido());
    }
    @Test void datosIncompletosNoSeInterpretanComoCero() {
        var r = servicio.evaluar(1, capacidad(null), semanal(), null, List.of());
        assertNull(r.aporteSugerido());
        assertNull(r.sugerido());
        assertEquals(Estado.INCOMPLETA, r.viabilidadRequerido());
        assertNull(r.meses().getFirst().capacidadRestante());
    }
    @Test void capacidadCeroONegativaNoProponeAportesPositivos() {
        for (String valor : List.of("0", "-20")) {
            var r = servicio.evaluar(1, capacidad(valor), semanal(), null, List.of());
            assertEquals(dinero("0"), r.aporteSugerido());
            assertNull(r.sugerido());
            assertEquals(Estado.NO_VIABLE, r.viabilidadRequerido());
        }
    }
    @Test void cuotaFinalAjustadaPermitePlanViable() {
        var c = calendario.calcular(dinero("100.00"), fecha("2027-01-01"), fecha("2027-01-18"), Frecuencia.semanal, null);
        var r = servicio.evaluar(1, capacidad("100"), c, null, List.of());
        assertEquals(dinero("33.34"), r.aporteSugerido());
        assertEquals(Estado.VIABLE, r.viabilidadRequerido());
        assertTrue(r.sugerido().cubreObjetivo());
    }
    @Test void consideraOtrosPlanesHastaElFinDelUltimoMes() {
        var c = calendario.calcular(dinero("100"), fecha("2027-01-01"), fecha("2027-01-10"), Frecuencia.mensual, null);
        var r = servicio.evaluar(1, capacidad("150"), c, null,
                List.of(new Compromiso(fecha("2027-01-25"), dinero("100")), new Compromiso(fecha("2027-02-01"), dinero("100"))));
        assertEquals(dinero("50"), r.aporteSugerido());
        assertEquals(Estado.NO_VIABLE, r.viabilidadRequerido());
        assertEquals(dinero("100"), r.meses().getFirst().otrosPlanes());
    }
    @Test void consultaAjenaNoConsultaPerfilNiCompromisos() {
        when(metas.findByIdAndUsuarioId(2L, 1L)).thenReturn(Optional.empty());
        assertThrows(MovimientoException.class, () -> servicio.proponer(1L, 2L, Frecuencia.mensual, null));
        verifyNoInteractions(perfiles, planes);
    }
}
