package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AdminEstadisticasResponse;
import com.smartahorro.smart_ahorro_api.repository.RolRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminEstadisticasService {
    private final UserRepository usuarios;
    private final RolRepository roles;

    public AdminEstadisticasService(UserRepository usuarios, RolRepository roles) {
        this.usuarios = usuarios;
        this.roles = roles;
    }

    // MySQL/InnoDB: los cuatro conteos comparten la misma instantanea de lectura.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AdminEstadisticasResponse consultar() {
        long usuariosTotal = usuarios.count();
        long usuariosActivos = usuarios.countByActivoTrue();
        long rolesTotal = roles.count();
        long rolesActivos = roles.countByActivoTrue();
        return new AdminEstadisticasResponse(usuariosTotal, usuariosActivos,
                usuariosTotal - usuariosActivos, rolesTotal, rolesActivos,
                rolesTotal - rolesActivos);
    }
}
