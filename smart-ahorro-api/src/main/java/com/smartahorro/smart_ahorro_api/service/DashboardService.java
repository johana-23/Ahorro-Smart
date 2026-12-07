package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.DashboardResponse;
import com.smartahorro.smart_ahorro_api.dto.PerfilResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final PerfilService perfilService;

    public DashboardService(PerfilService perfilService) {
        this.perfilService = perfilService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse obtenerDashboard(Long usuarioId) {
        PerfilResponse p = perfilService.consultar(usuarioId);

        DashboardResponse.PerfilDTO perfil = new DashboardResponse.PerfilDTO();
        perfil.setIngresosAproximados(p.ingresosAproximados());
        perfil.setGastosMensuales(p.gastosMensuales());
        perfil.setDineroBolsilloEstimado(p.dineroBolsilloEstimado());
        perfil.setSaldoActual(p.saldoActual());
        perfil.setFechaReferencia(p.fechaReferencia());

        DashboardResponse r = new DashboardResponse();
        r.setNombreUsuario(p.nombreUsuario());
        r.setPerfil(perfil);
        r.setMetas(List.of());
        r.setMovimientos(List.of());
        return r;
    }
}