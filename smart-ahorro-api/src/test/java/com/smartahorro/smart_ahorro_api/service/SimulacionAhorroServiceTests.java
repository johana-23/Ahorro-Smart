package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.SimularMetaRequest;
import com.smartahorro.smart_ahorro_api.dto.SimularMetaRequest.Escenario;
import com.smartahorro.smart_ahorro_api.dto.ViabilidadPlanResponse.Estado;
import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.entity.Perfil;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository.*;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimulacionAhorroServiceTests {
    private final MetaAhorroRepository metas = mock(MetaAhorroRepository.class);
    private final PerfilRepository perfiles = mock(PerfilRepository.class);
    private final PlanAhorroRepository planes = mock(PlanAhorroRepository.class);
    private final CalendarioAhorroService calendario = new CalendarioAhorroService();
    private final CapacidadAhorroService capacidad = new CapacidadAhorroService();
    private final SimulacionAhorroService servicio = new SimulacionAhorroService(metas, perfiles, planes,
            capacidad, calendario, new ProyeccionAhorroService(calendario),
            new ViabilidadPlanService(metas, perfiles, planes, capacidad, calendario));
    private final LocalDateTime ahora = LocalDateTime.parse("2027-01-10T10:00:00");
    private final MetaAhorro meta = new MetaAhorro(1L, "Meta", dinero("1000"), dinero("400"), fecha("2026-12-10"), 3);
    private static BigDecimal dinero(String v) { return new BigDecimal(v).setScale(2); }
    private static LocalDate fecha(String v) { return LocalDate.parse(v); }
    @BeforeEach void preparar() {
        when(metas.findByIdAndUsuarioId(2L, 1L)).thenReturn(Optional.of(meta));
        when(planes.listarPorMeta(1L, 2L)).thenReturn(List.of());
        when(planes.compromisosOtrosPlanes(eq(1L), eq(2L), any(), eq(ahora))).thenReturn(List.of());
        when(perfiles.findByUsuarioId(1L)).thenReturn(Optional.empty());
    }
    private void plan(List<CuotaPersistida> cuotas) {
        when(planes.listarPorMeta(1L, 2L)).thenReturn(List.of(new Plan(3, 2, dinero("200"), "mensual",
                dinero("200"), "mensual", fecha("2026-12-10"), fecha("2027-03-10"), dinero("300"), "activo")));
        when(planes.cuotas(1L, 3L, ahora)).thenReturn(cuotas);
    }
    private CuotaPersistida cuota(long id, String dia, String registrado, String pendiente) {
        return new CuotaPersistida(id, 3, fecha(dia), dinero("300"), "parcial", dinero(registrado), dinero(pendiente));
    }
    @Test void calendarioRealNoDuplicaCreditoNiInventaCuotas() {
        plan(List.of(cuota(1, "2027-01-05", "200", "100"), cuota(2, "2027-02-10", "0", "300")));
        var r = servicio.compararEn(1, 2, new SimularMetaRequest(List.of()), ahora);
        assertEquals(dinero("600"), r.montoPendiente());
        assertEquals(dinero("400"), r.planVigente().proyectadoCalendario());
        assertEquals(dinero("200"), r.planVigente().faltanteCalendario());
        assertEquals(dinero("100"), r.planVigente().pendienteVencido());
        assertNull(r.planVigente().fechaEstimada());
        assertEquals(Estado.INCOMPLETA, r.planVigente().evaluacion().viabilidad());
    }
    @Test void alternativasCambianObjetivoYPlazoSinModificarMeta() {
        var r = servicio.compararEn(1, 2, new SimularMetaRequest(List.of(
                new Escenario("800", 2, Frecuencia.mensual, "400"),
                new Escenario(null, null, Frecuencia.mensual, "0"))), ahora);
        assertEquals(fecha("2027-02-10"), r.alternativas().getFirst().proyeccion().fechaLimite());
        assertEquals(dinero("400"), r.alternativas().getFirst().proyeccion().montoPendiente());
        assertNull(r.alternativas().get(1).evaluacion());
        assertEquals(dinero("1000"), meta.getMontoObjetivo());
        assertEquals(3, meta.getPlazoMeses());
        verify(metas).findByIdAndUsuarioId(2L, 1L);
        verifyNoMoreInteractions(metas);
    }
    @Test void capacidadConsideraOtrosPlanesDelMismoMes() {
        var p = mock(Perfil.class);
        when(p.getIngresosAproximados()).thenReturn(dinero("1000"));
        when(p.getGastosMensuales()).thenReturn(dinero("500"));
        when(p.getCompromisosMensuales()).thenReturn(dinero("100"));
        when(perfiles.findByUsuarioId(1L)).thenReturn(Optional.of(p));
        when(planes.compromisosOtrosPlanes(1, 2, fecha("2027-03-31"), ahora))
                .thenReturn(List.of(new Compromiso(fecha("2027-02-25"), dinero("200"))));
        var r = servicio.compararEn(1, 2, new SimularMetaRequest(List.of(
                new Escenario(null, null, Frecuencia.mensual, "300"))), ahora);
        assertEquals(Estado.NO_VIABLE, r.alternativas().getFirst().evaluacion().viabilidad());
        assertEquals(dinero("200"), r.alternativas().getFirst().evaluacion().meses().getFirst().otrosPlanes());
    }
    @Test void cuotasVencidasSeProyectanHoyYCoberturaSeLimitaAlPendiente() {
        plan(List.of(cuota(1, "2027-01-05", "0", "300"), cuota(2, "2027-01-06", "0", "300"),
                cuota(3, "2027-02-10", "0", "300")));
        var r = servicio.compararEn(1, 2, new SimularMetaRequest(List.of()), ahora);
        assertEquals(ahora.toLocalDate(), r.planVigente().fechaEstimada());
        assertEquals(dinero("900"), r.planVigente().pendienteCuotas());
        assertEquals(dinero("600"), r.planVigente().proyectadoCalendario());
    }
    @Test void metaAjenaNoConsultaPlanesNiPerfil() {
        when(metas.findByIdAndUsuarioId(9L, 1L)).thenReturn(Optional.empty());
        assertThrows(MovimientoException.class, () -> servicio.compararEn(1, 9, new SimularMetaRequest(List.of()), ahora));
        verifyNoInteractions(perfiles, planes);
    }
    @Test void vencimientoPasadoNoReconstruyeReservaHistorica() {
        var r = servicio.compararEn(1, 2, new SimularMetaRequest(List.of(
                new Escenario(null, 1, Frecuencia.mensual, "300"))), ahora.plusDays(1));
        assertNull(r.alternativas().getFirst().proyeccion().faltanteAlVencimiento());
        assertNull(r.alternativas().getFirst().evaluacion());
    }
    @Test void rechazaMontosInvalidosYLimiteDeEscenarios() {
        var e = new Escenario(null, null, Frecuencia.mensual, "-1");
        assertThrows(MovimientoException.class, () -> servicio.compararEn(1, 2, new SimularMetaRequest(List.of(e)), ahora));
        assertThrows(MovimientoException.class, () -> servicio.compararEn(1, 2, new SimularMetaRequest(List.of(e,e,e,e)), ahora));
    }
}
