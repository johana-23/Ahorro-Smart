package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.AuditoriaAccesoRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminAuditoriaServiceTests {
    private final AuditoriaAccesoRepository repo = mock(AuditoriaAccesoRepository.class);
    private final AdminAuditoriaService servicio = new AdminAuditoriaService(repo);
    private final LocalDateTime fecha = LocalDateTime.of(2026, 12, 9, 15, 30);

    @Test void consultaPaginadaConDetalles() {
        var evento = new AuditoriaAcceso(7L, "ESTADO_USUARIO_CAMBIADO", "USUARIO", 9L,
                Map.of("activo", true), Map.of("activo", false), "Cambio autorizado", fecha,
                "ADMINISTRACION", "EXITOSO");
        var pagina = PageRequest.of(1, 20);
        when(repo.buscar(null, "", "", null, null, null, "", pagina))
                .thenReturn(new PageImpl<>(List.of(evento), pagina, 21));
        var respuesta = servicio.listar(null, "", "", null, null, null, "", 2, 20);
        assertEquals(2, respuesta.pagina());
        assertEquals(20, respuesta.tamano());
        assertEquals(21L, respuesta.total());
        var item = respuesta.items().getFirst();
        assertEquals(7L, item.actorId());
        assertEquals(9L, item.objetivoId());
        assertEquals("ESTADO_USUARIO_CAMBIADO", item.accion());
        assertEquals("USUARIO", item.objetivoTipo());
        assertEquals(Map.of("activo", true), item.antes());
        assertEquals(Map.of("activo", false), item.despues());
        assertEquals(fecha, item.fecha());
        assertEquals("Cambio autorizado", item.motivo());
        assertEquals("ADMINISTRACION", item.origen());
        assertEquals("EXITOSO", item.resultado());
        verify(repo).buscar(null, "", "", null, null, null, "", pagina);
        verifyNoMoreInteractions(repo);
    }

    @Test void filtraYNormalizaCodigos() {
        var pagina = PageRequest.of(0, 10);
        var hasta = fecha.plusDays(1);
        when(repo.buscar(7L, "ROL_CREADO", "ROL", 3L, fecha, hasta, "EXITOSO", pagina))
                .thenReturn(Page.empty(pagina));
        var respuesta = servicio.listar(7L, " rol_creado ", "rol", 3L, fecha, hasta, "exitoso", 1, 10);
        assertTrue(respuesta.items().isEmpty());
        assertEquals(0L, respuesta.total());
        verify(repo).buscar(7L, "ROL_CREADO", "ROL", 3L, fecha, hasta, "EXITOSO", pagina);
    }

    @Test void conservaEventosDelSistemaYCamposNulos() {
        var evento = new AuditoriaAcceso(null, "ROL_BASE_CREADO", "ROL", 1L,
                null, Map.of("codigo", "USUARIO"), null, fecha, "SISTEMA", "EXITOSO");
        var pagina = PageRequest.of(0, 20);
        when(repo.buscar(null, "", "", null, null, null, "", pagina))
                .thenReturn(new PageImpl<>(List.of(evento), pagina, 1));
        var item = servicio.listar(null, null, null, null, null, null, null, 1, 20).items().getFirst();
        assertNull(item.actorId());
        assertNull(item.antes());
        assertNull(item.motivo());
        assertEquals("SISTEMA", item.origen());
    }

    @Test void rechazaPaginacionInvalida() {
        for (int[] valores : List.of(new int[]{0, 20}, new int[]{1, 0}, new int[]{1, 101},
                new int[]{Integer.MAX_VALUE, 100})) {
            invalido(() -> servicio.listar(null, "", "", null, null, null, "", valores[0], valores[1]));
        }
    }

    @Test void rechazaIdentificadoresInvalidos() {
        invalido(() -> servicio.listar(0L, "", "", null, null, null, "", 1, 20));
        invalido(() -> servicio.listar(null, "", "", -1L, null, null, "", 1, 20));
    }

    @Test void rechazaRangoInvertidoOFechaFueraDeMysql() {
        invalido(() -> servicio.listar(null, "", "", null, fecha, fecha.minusSeconds(1), "", 1, 20));
        invalido(() -> servicio.listar(null, "", "", null, fecha.withYear(999), null, "", 1, 20));
    }

    @Test void rechazaCodigosInvalidos() {
        invalido(() -> servicio.listar(null, "a".repeat(61), "", null, null, null, "", 1, 20));
        invalido(() -> servicio.listar(null, "", "ROL;", null, null, null, "", 1, 20));
        invalido(() -> servicio.listar(null, "", "", null, null, null, "a".repeat(21), 1, 20));
    }

    private void invalido(org.junit.jupiter.api.function.Executable accion) {
        var error = assertThrows(AdministracionException.class, accion);
        assertEquals(HttpStatus.BAD_REQUEST, error.status());
        verifyNoInteractions(repo);
    }
}
