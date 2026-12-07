package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse;
import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse.Estado;
import com.smartahorro.smart_ahorro_api.entity.Perfil;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;

@Service
public class CapacidadAhorroService {
    // Estimación mensual declarada, independiente del saldo disponible y de los planes activos.
    public CapacidadAhorroResponse calcular(Perfil perfil) {
        if (perfil == null || perfil.getIngresosAproximados() == null
                || perfil.getGastosMensuales() == null || perfil.getCompromisosMensuales() == null) {
            return new CapacidadAhorroResponse(null, Estado.INCOMPLETA);
        }
        BigDecimal capacidad = perfil.getIngresosAproximados()
                .subtract(perfil.getGastosMensuales())
                .subtract(perfil.getCompromisosMensuales());
        Estado estado = switch (capacidad.signum()) {
            case 1 -> Estado.POSITIVA;
            case -1 -> Estado.NEGATIVA;
            default -> Estado.CERO;
        };
        return new CapacidadAhorroResponse(capacidad, estado);
    }
}
