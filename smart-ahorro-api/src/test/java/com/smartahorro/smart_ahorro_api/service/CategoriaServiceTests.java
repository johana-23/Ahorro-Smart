package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.Categoria;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.CategoriaRepository;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CategoriaServiceTests {
    private final CategoriaRepository repo=mock(CategoriaRepository.class);
    private final CategoriaService servicio=new CategoriaService(repo);
    private Categoria nueva(boolean activa) {
        Categoria c=new Categoria("Viajes",null); ReflectionTestUtils.setField(c,"id",9L);
        c.actualizar("Viajes",null,activa); return c;
    }
    @Test void listaCategoriaNuevaSinListaFija() {
        Categoria c=nueva(true); when(repo.findAllByActivaTrueOrderByNombreCategoriaAscIdAsc()).thenReturn(List.of(c));
        assertEquals("Viajes",servicio.listar().getFirst().nombreCategoria());
    }
    @Test void validaNuevaActivaConBloqueo() {
        Categoria c=nueva(true); when(repo.findByIdForShare(9L)).thenReturn(Optional.of(c));
        assertDoesNotThrow(()->servicio.validar(9L)); verify(repo).findByIdForShare(9L);
    }
    @Test void rechazaInactiva() {
        Categoria c=nueva(false); when(repo.findByIdForShare(9L)).thenReturn(Optional.of(c));
        assertThrows(MovimientoException.class,()->servicio.validar(9L));
    }
    @Test void rechazaInexistente() {
        when(repo.findByIdForShare(9L)).thenReturn(Optional.empty());
        assertThrows(MovimientoException.class,()->servicio.validar(9L));
    }
    @Test void conservaNombreHistoricoInactivo() {
        Categoria c=nueva(false); when(repo.findById(9L)).thenReturn(Optional.of(c));
        assertEquals("Viajes",servicio.nombre(9L));
    }
}
