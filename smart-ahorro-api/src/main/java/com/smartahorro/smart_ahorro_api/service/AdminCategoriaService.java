package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.entity.Categoria;
import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.*;
import com.smartahorro.smart_ahorro_api.security.PermisoCodigo;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminCategoriaService {
    private final CategoriaRepository categorias;
    private final GastoRepository gastos;
    private final SeguridadAdministrativa seguridad;
    private final AuditoriaAccesoRepository auditoria;

    public AdminCategoriaService(CategoriaRepository categorias, GastoRepository gastos,
            SeguridadAdministrativa seguridad, AuditoriaAccesoRepository auditoria) {
        this.categorias = categorias;
        this.gastos = gastos;
        this.seguridad = seguridad;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly=true)
    public List<AdminCategoriaResponse> listar() {
        return categorias.findAllByOrderByNombreCategoriaAscIdAsc().stream().map(AdminCategoriaService::respuesta).toList();
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public AdminCategoriaResponse crear(long actor, String jti, AdminCategoriaCrearRequest req) {
        if (req == null) throw invalido();
        String nombre = obligatorio(req.nombre(), 50);
        String desc = descripcion(req.descripcion());
        String motivo = obligatorio(req.motivo(), 255);
        seguridad.bloquearYAutorizar(actor, jti, actor, PermisoCodigo.ADM_CATEGORIAS);
        if (categorias.existsByNombreCategoria(nombre)) throw duplicada();
        Categoria c;
        try {
            c = categorias.saveAndFlush(new Categoria(nombre, desc));
        } catch (DataIntegrityViolationException ex) {
            throw conflicto("CATEGORIA_CONFLICTO", "No se pudo guardar la categoria por una restriccion de integridad");
        }
        registrar(actor, "CATEGORIA_CREADA", c, null, motivo);
        return respuesta(c);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public AdminCategoriaResponse editar(long actor, String jti, long id, AdminCategoriaEditarRequest req) {
        if (id <= 0 || req == null || (req.nombre() == null && req.descripcion() == null && req.activa() == null)) throw invalido();
        String motivo = obligatorio(req.motivo(), 255);
        seguridad.bloquearYAutorizar(actor, jti, actor, PermisoCodigo.ADM_CATEGORIAS);
        Categoria c = categorias.findByIdForUpdate(id).orElseThrow(() ->
                new AdministracionException(HttpStatus.NOT_FOUND, "NOT_FOUND", "La categoria no existe"));
        String nombre = req.nombre() == null ? c.getNombreCategoria() : obligatorio(req.nombre(), 50);
        String desc = req.descripcion() == null ? c.getDescripcion() : descripcion(req.descripcion());
        boolean activa = req.activa() == null ? c.isActiva() : req.activa();
        if (nombre.equals(c.getNombreCategoria()) && Objects.equals(desc, c.getDescripcion()) && activa == c.isActiva())
            return respuesta(c);
        if (!nombre.equals(c.getNombreCategoria())) {
            if (gastos.existsByCategoriaId(id)) throw conflicto("CATEGORIA_EN_USO", "No puede renombrar una categoria con gastos asociados");
            if (categorias.existsByNombreCategoriaAndIdNot(nombre, id)) throw duplicada();
        }
        Map<String, Object> antes = estado(c);
        c.actualizar(nombre, desc, activa);
        try {
            categorias.flush();
        } catch (DataIntegrityViolationException ex) {
            throw conflicto("CATEGORIA_CONFLICTO", "No se pudo guardar la categoria por una restriccion de integridad");
        }
        registrar(actor, "CATEGORIA_MODIFICADA", c, antes, motivo);
        return respuesta(c);
    }

    private void registrar(long actor, String accion, Categoria c, Map<String, Object> antes, String motivo) {
        auditoria.save(new AuditoriaAcceso(actor, accion, "CATEGORIA", c.getId(), antes, estado(c), motivo,
                LocalDateTime.now(ZoneOffset.UTC), "ADMINISTRACION", "EXITOSO"));
    }
    private static Map<String, Object> estado(Categoria c) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("nombre", c.getNombreCategoria());
        datos.put("descripcion", c.getDescripcion());
        datos.put("activa", c.isActiva());
        return datos;
    }
    private static AdminCategoriaResponse respuesta(Categoria c) {
        return new AdminCategoriaResponse(c.getId(), c.getNombreCategoria(), c.getDescripcion(), c.isActiva());
    }
    private static String obligatorio(String valor, int max) {
        if (valor == null || valor.isBlank() || valor.length() > max) throw invalido();
        return valor.strip();
    }
    private static String descripcion(String valor) {
        if (valor == null || valor.isBlank()) return null;
        if (valor.length() > 200) throw invalido();
        return valor.strip();
    }
    private static AdministracionException invalido() {
        return new AdministracionException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Datos invalidos");
    }
    private static AdministracionException duplicada() { return conflicto("CATEGORIA_DUPLICADA", "El nombre de categoria ya existe"); }
    private static AdministracionException conflicto(String codigo, String mensaje) {
        return new AdministracionException(HttpStatus.CONFLICT, codigo, mensaje);
    }
}
