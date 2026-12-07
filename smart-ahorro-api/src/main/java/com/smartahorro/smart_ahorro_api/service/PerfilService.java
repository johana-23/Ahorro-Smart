package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.PerfilRequest;
import com.smartahorro.smart_ahorro_api.dto.PerfilResponse;
import com.smartahorro.smart_ahorro_api.entity.Perfil;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.repository.PerfilRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PerfilService {
    private final UserRepository usuarios;
    private final PerfilRepository perfiles;
    private final SaldoDisponibleService saldos;
    private final CapacidadAhorroService capacidades;

    public PerfilService(UserRepository usuarios, PerfilRepository perfiles, SaldoDisponibleService saldos,
            CapacidadAhorroService capacidades) {
        this.usuarios = usuarios;
        this.perfiles = perfiles;
        this.saldos = saldos;
        this.capacidades = capacidades;
    }

    @Transactional(readOnly = true)
    public PerfilResponse consultar(Long usuarioId) {
        User usuario = usuarios.findById(usuarioId).orElseThrow(PerfilService::sesionInvalida);
        return respuesta(usuario, perfiles.findByUsuarioId(usuarioId).orElse(null));
    }

    @Transactional
    public PerfilResponse actualizar(Long usuarioId, PerfilRequest datos) {
        // Serializa actualizaciones y la creación inicial del perfil por usuario.
        User usuario = usuarios.findByIdForUpdate(usuarioId).orElseThrow(PerfilService::sesionInvalida);
        Perfil perfil = perfiles.findByUsuarioId(usuarioId).orElse(null);
        if (perfil == null) {
            perfil = new Perfil(usuarioId, datos.ingresosAproximados(), datos.gastosMensuales());
        } else {
            perfil.actualizarEstimaciones(datos.ingresosAproximados(), datos.gastosMensuales());
        }
        perfil.actualizarCompromisos(datos.compromisosMensuales());
        usuario.actualizarNombre(datos.nombre());
        // Usuario gestionado por JPA: nombre y perfil se confirman en una única transacción.
        perfiles.saveAndFlush(perfil);
        return respuesta(usuario, perfil);
    }

    private PerfilResponse respuesta(User usuario, Perfil perfil) {
        var saldo = saldos.calcular(usuario.getId(), LocalDateTime.now(ZoneId.of("America/Bogota")));
        return new PerfilResponse(usuario.getId(), usuario.getName(), usuario.getEmail(),
                perfil == null ? null : perfil.getIngresosAproximados(),
                perfil == null ? null : perfil.getGastosMensuales(),
                perfil == null ? null : perfil.getDineroBolsilloEstimado(),
                saldo.monto(), saldo.fechaReferencia(),
                perfil == null ? null : perfil.getCompromisosMensuales(), capacidades.calcular(perfil));
    }

    private static ResponseStatusException sesionInvalida() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario autenticado no encontrado");
    }
}
