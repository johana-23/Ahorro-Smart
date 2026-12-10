package com.smartahorro.smart_ahorro_api.dto;

import java.util.List;

public record PaginaAdministrativa<T>(List<T> items, int pagina, int tamano, long total) {}
