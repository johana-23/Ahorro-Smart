package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.GastoRequest;
import com.smartahorro.smart_ahorro_api.dto.MovimientoConfirmacionResponse;
import com.smartahorro.smart_ahorro_api.entity.Gasto;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.GastoRepository;
import java.math.BigDecimal;
import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GastoCategoriasTests {
    private final GastoRepository repo=mock(GastoRepository.class);
    private final MovimientoFinancieroService finanzas=mock(MovimientoFinancieroService.class);
    private final IdempotenciaMovimientoService idempotencia=mock(IdempotenciaMovimientoService.class);
    private final CategoriaService categorias=mock(CategoriaService.class);
    private final GastoService servicio=new GastoService(repo,finanzas,idempotencia,categorias);
    private final LocalDate dia=MovimientoFinancieroService.ahora().toLocalDate().minusDays(1);
    private GastoRequest datos(long cat,String clave) {
        return new GastoRequest("10",dia,LocalTime.NOON,"Compra", "variable",cat,clave);
    }
    private Gasto existente() {
        Gasto g=new Gasto(2L,new BigDecimal("9.00"),dia,LocalTime.NOON,"Compra vieja","variable",4L);
        ReflectionTestUtils.setField(g,"id",8L);
        when(repo.findByIdAndUsuarioId(8L,2L)).thenReturn(Optional.of(g)); return g;
    }
    @Test void conservaCategoriaHistoricaSinExigirActividad() {
        existente(); when(categorias.nombre(4L)).thenReturn("Otros");
        var r=servicio.actualizar(2,8,datos(4,null));
        assertEquals(4L,r.categoriaId()); assertEquals("Otros",r.categoriaNombre());
        verify(categorias,never()).validar(any()); verify(repo).saveAndFlush(any());
    }
    @Test void reclasificacionInactivaRechazada() {
        Gasto g=existente(); doThrow(MovimientoException.invalido("Inactiva")).when(categorias).validar(5L);
        assertThrows(MovimientoException.class,()->servicio.actualizar(2,8,datos(5,null)));
        assertEquals(4L,g.getCategoriaId()); verify(repo,never()).saveAndFlush(any());
    }
    @Test void nuevoGastoConCategoriaInactivaRechazado() {
        String clave="00000000-0000-0000-0000-000000000001";
        when(idempotencia.clave(clave)).thenReturn(clave);
        when(idempotencia.repetida(eq(2L),eq(clave),eq("gasto"),isNull())).thenReturn(Optional.empty());
        doThrow(MovimientoException.invalido("Inactiva")).when(categorias).validar(5L);
        assertThrows(MovimientoException.class,()->servicio.registrar(2,datos(5,clave)));
        verify(repo,never()).saveAndFlush(any());
    }
    @Test void reintentoConfirmadoNoCambiaCategoriaNiDuplicaGasto() {
        String clave="00000000-0000-0000-0000-000000000001";
        when(idempotencia.clave(clave)).thenReturn(clave);
        var confirmacion=new MovimientoConfirmacionResponse(2,8,"gasto",true,true);
        when(idempotencia.repetida(eq(2L),eq(clave),eq("gasto"),isNull())).thenReturn(Optional.of(confirmacion));
        assertEquals(confirmacion,servicio.registrar(2,datos(5,clave)));
        verifyNoInteractions(categorias,repo);
    }
}
