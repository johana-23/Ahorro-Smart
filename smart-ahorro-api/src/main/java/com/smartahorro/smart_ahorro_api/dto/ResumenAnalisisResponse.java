package com.smartahorro.smart_ahorro_api.dto;

/** Respuesta local; nunca se envía directamente a un proveedor externo. */
public record ResumenAnalisisResponse(PatronesConsumoResponse patrones,
        RecomendacionesFinancierasResponse recomendaciones, boolean datosSuficientesIa) {}
