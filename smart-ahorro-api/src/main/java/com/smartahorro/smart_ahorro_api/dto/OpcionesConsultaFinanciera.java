package com.smartahorro.smart_ahorro_api.dto;

import java.util.List;

/** Catálogo global de categorías y metas del usuario autenticado para las consultas de lectura. */
public record OpcionesConsultaFinanciera(List<Opcion> categorias, List<Opcion> metas) {
    public OpcionesConsultaFinanciera { categorias=List.copyOf(categorias); metas=List.copyOf(metas); }
    public record Opcion(long id, String nombre) {}
}
