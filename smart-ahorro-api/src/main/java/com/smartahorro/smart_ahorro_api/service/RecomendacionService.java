package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.PatronesConsumoResponse;
import com.smartahorro.smart_ahorro_api.dto.RecomendacionesFinancierasResponse;
import org.springframework.stereotype.Service;

/** Una única fuente de recomendaciones internas, compartida por análisis y dashboard. */
@Service
public class RecomendacionService {

    /** Reutiliza los indicadores ya calculados; no vuelve a consultar ni persiste. */
    public RecomendacionesFinancierasResponse generarRecomendaciones(PatronesConsumoResponse patrones) {
        return MotorRecomendacionesFinancieras.generar(patrones);
    }
}
