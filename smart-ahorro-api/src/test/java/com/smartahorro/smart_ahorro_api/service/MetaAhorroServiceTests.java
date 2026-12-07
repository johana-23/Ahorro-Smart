package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.AporteMetaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MetaAhorroServiceTests {
    private final MetaAhorroRepository repo = mock(MetaAhorroRepository.class);
    private final MetaAhorroService service = new MetaAhorroService(repo, mock(AporteMetaRepository.class),
            mock(MovimientoFinancieroService.class), mock(IdempotenciaMovimientoService.class),
            mock(AlertasAhorroService.class));

    private MetaAhorro meta(String actual) {
        MetaAhorro m = new MetaAhorro() {};
        ReflectionTestUtils.setField(m, "id", 7L);
        ReflectionTestUtils.setField(m, "usuarioId", 1L);
        ReflectionTestUtils.setField(m, "nombreMeta", "Viaje");
        ReflectionTestUtils.setField(m, "montoActual", new BigDecimal(actual));
        ReflectionTestUtils.setField(m, "montoObjetivo", new BigDecimal("100.00"));
        ReflectionTestUtils.setField(m, "fechaInicio", LocalDate.of(2026,12,6));
        ReflectionTestUtils.setField(m, "plazoMeses", 3);
        ReflectionTestUtils.setField(m, "estadoMeta", "en_progreso");
        return m;
    }

    @Test void consultaPropiaConImportesExactos() {
        when(repo.findByIdAndUsuarioId(7L, 1L)).thenReturn(Optional.of(meta("20.25")));
        var r = service.consultar(1,7);
        assertEquals("79.75", r.montoPendiente());
        assertEquals(new BigDecimal("20.25"), r.progreso());
        assertEquals(LocalDate.of(2027,3,6), r.fechaLimite());
        assertFalse(r.tieneImagen());
    }

    @Test void recursoAjenoOInexistenteNoSeExpone() {
        when(repo.findByIdAndUsuarioId(7L, 2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(MovimientoException.class,
                () -> service.consultar(2,7)).status());
        verify(repo, never()).findById(anyLong());
    }

    @Test void progresoVisualLimitadoSinModificarReservaHistorica() {
        when(repo.findByIdAndUsuarioId(7L,1L)).thenReturn(Optional.of(meta("150.00")));
        var r = service.consultar(1,7);
        assertEquals(new BigDecimal("100.00"),r.progreso());
        assertEquals("150.00",r.montoActual());
        assertEquals("0.00",r.montoPendiente());
    }

    @Test void listadoPaginadoPorPropietario() {
        var p = PageRequest.of(0,10);
        when(repo.findByUsuarioIdOrderByIdDesc(1L,p)).thenReturn(new PageImpl<>(List.of(meta("0.00")),p,1));
        var r = service.listar(1,0,10);
        assertEquals(1L,r.usuarioId());
        assertEquals(1,r.contenido().size());
        assertEquals(7L,r.contenido().getFirst().id());
        verify(repo).findByUsuarioIdOrderByIdDesc(1L,p);
    }

    @Test void rechazaPaginacionFueraDeLimites() {
        assertThrows(MovimientoException.class, () -> service.listar(1,0,51));
        verifyNoInteractions(repo);
    }
}
