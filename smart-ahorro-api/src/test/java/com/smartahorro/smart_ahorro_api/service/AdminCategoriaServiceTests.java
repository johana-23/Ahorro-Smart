package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.entity.*;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminCategoriaServiceTests {
    private final CategoriaRepository categorias = mock(CategoriaRepository.class);
    private final GastoRepository gastos = mock(GastoRepository.class);
    private final SeguridadAdministrativa seguridad = mock(SeguridadAdministrativa.class);
    private final AuditoriaAccesoRepository auditoria = mock(AuditoriaAccesoRepository.class);
    private final AdminCategoriaService servicio = new AdminCategoriaService(categorias,gastos,seguridad,auditoria);

    private Categoria categoria(long id, String nombre, boolean activa) {
        Categoria c = new Categoria(nombre, "Original");
        ReflectionTestUtils.setField(c, "id", id);
        c.actualizar(nombre, "Original", activa);
        return c;
    }
    private Categoria existente() {
        Categoria c = categoria(4,"Otros",true);
        when(categorias.findByIdForUpdate(4L)).thenReturn(Optional.of(c));
        return c;
    }
    @Test void listaIncluyeInactivas() {
        Categoria a = categoria(4,"Otros",true), b = categoria(5,"Viajes",false);
        when(categorias.findAllByOrderByNombreCategoriaAscIdAsc()).thenReturn(List.of(a,b));
        assertEquals(List.of(true,false),servicio.listar().stream().map(AdminCategoriaResponse::activa).toList());
    }
    @Test void creaActivaConAuditoria() {
        when(categorias.saveAndFlush(any(Categoria.class))).thenAnswer(inv -> {
            Categoria c=inv.getArgument(0); ReflectionTestUtils.setField(c,"id",9L); return c;
        });
        var r=servicio.crear(1,"jti",new AdminCategoriaCrearRequest(" Viajes "," ","Alta"));
        assertEquals("Viajes",r.nombre()); assertTrue(r.activa()); assertNull(r.descripcion());
        verify(seguridad).bloquearYAutorizar(1,"jti",1,PermisoCodigo.ADM_CATEGORIAS);
        var cap=ArgumentCaptor.forClass(AuditoriaAcceso.class); verify(auditoria).save(cap.capture());
        assertEquals("CATEGORIA_CREADA",cap.getValue().getAccion());
        assertEquals(9L,cap.getValue().getObjetivoId()); assertNull(cap.getValue().getAntes());
    }
    @Test void rechazaDuplicada() {
        when(categorias.existsByNombreCategoria("Otros")).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT,assertThrows(AdministracionException.class,()->
                servicio.crear(1,"jti",new AdminCategoriaCrearRequest("Otros",null,"Alta"))).status());
        verify(categorias,never()).saveAndFlush(any()); verifyNoInteractions(auditoria);
    }
    @Test void impideRenombrarCategoriaUsada() {
        Categoria c=existente(); when(gastos.existsByCategoriaId(4L)).thenReturn(true);
        assertEquals("CATEGORIA_EN_USO",assertThrows(AdministracionException.class,()->
                servicio.editar(1,"jti",4,new AdminCategoriaEditarRequest("Viajes",null,null,"Renombrar"))).codigo());
        assertEquals("Otros",c.getNombreCategoria()); verifyNoInteractions(auditoria);
    }
    @Test void renombraCategoriaSinGastos() {
        existente(); var r=servicio.editar(1,"jti",4,new AdminCategoriaEditarRequest("Viajes",null,null,"Renombrar"));
        assertEquals(4L,r.id()); assertEquals("Viajes",r.nombre()); verify(categorias).flush(); verify(auditoria).save(any());
    }
    @Test void desactivaYEditaDescripcionSinReclasificarGastos() {
        Categoria c=existente();
        var r=servicio.editar(1,"jti",4,new AdminCategoriaEditarRequest(null,"Actualizada",false,"Desactivar"));
        assertFalse(r.activa()); assertEquals("Otros",r.nombre()); assertEquals("Actualizada",c.getDescripcion());
        verifyNoInteractions(gastos);
        var cap=ArgumentCaptor.forClass(AuditoriaAcceso.class); verify(auditoria).save(cap.capture());
        assertEquals(true,cap.getValue().getAntes().get("activa")); assertEquals(false,cap.getValue().getDespues().get("activa"));
    }
    @Test void mismoEstadoNoDuplicaAuditoria() {
        existente(); servicio.editar(1,"jti",4,new AdminCategoriaEditarRequest(null,null,true,"Sin cambio"));
        verify(categorias,never()).flush(); verifyNoInteractions(auditoria);
    }
    @Test void rechazaMotivoVacio() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(AdministracionException.class,()->
                servicio.crear(1,"jti",new AdminCategoriaCrearRequest("Viajes",null," "))).status());
        verifyNoInteractions(seguridad,categorias,auditoria);
    }
    @Test void sinPermisoNoEscribe() {
        when(seguridad.bloquearYAutorizar(1,"jti",1,PermisoCodigo.ADM_CATEGORIAS)).thenThrow(
                new AdministracionException(HttpStatus.FORBIDDEN,"FORBIDDEN","Permiso insuficiente"));
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(AdministracionException.class,()->
                servicio.crear(1,"jti",new AdminCategoriaCrearRequest("Viajes",null,"Alta"))).status());
        verifyNoInteractions(categorias,auditoria);
    }
}
