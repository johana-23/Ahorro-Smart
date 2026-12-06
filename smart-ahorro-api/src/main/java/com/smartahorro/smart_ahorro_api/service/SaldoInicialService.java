package com.smartahorro.smart_ahorro_api.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.smartahorro.smart_ahorro_api.dto.AjusteSaldoInicialRequest;
import com.smartahorro.smart_ahorro_api.dto.SaldoInicialRequest;
import com.smartahorro.smart_ahorro_api.dto.SaldoInicialResponse;
import com.smartahorro.smart_ahorro_api.dto.SaldoInicialResponse.Ajuste;
import com.smartahorro.smart_ahorro_api.dto.SaldoInicialResponse.ConfirmacionAjuste;
import com.smartahorro.smart_ahorro_api.dto.SaldoInicialResponse.Historial;
import com.smartahorro.smart_ahorro_api.entity.User;
import com.smartahorro.smart_ahorro_api.repository.SaldoInicialRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;

@Service
public class SaldoInicialService {
    private static final ZoneId ZONA = ZoneId.of("America/Bogota");
    private final UserRepository usuarios;
    private final SaldoInicialRepository registros;
    private final SaldoDisponibleService disponibles;

    public SaldoInicialService(UserRepository usuarios, SaldoInicialRepository registros,
            SaldoDisponibleService disponibles) {
        this.usuarios = usuarios;
        this.registros = registros;
        this.disponibles = disponibles;
    }

    @Transactional(readOnly = true)
    public SaldoInicialResponse consultar(long usuarioId) {
        return respuesta(usuarios.findById(usuarioId).orElseThrow(SaldoInicialService::sesionInvalida),
                LocalDateTime.now(ZONA));
    }

    @Transactional
    public SaldoInicialResponse registrar(long usuarioId, SaldoInicialRequest datos) {
        User usuario = bloquearUsuario(usuarioId);
        if (registros.buscar(usuarioId).isPresent()) throw conflicto("El saldo inicial ya existe");
        LocalDateTime ahora = LocalDateTime.now(ZONA).truncatedTo(ChronoUnit.MICROS);
        try {
            registros.registrar(usuarioId, datos.monto(), ahora);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw conflicto("El saldo inicial ya existe");
        }
        return respuesta(usuario, ahora);
    }

    @Transactional(readOnly = true)
    public Historial historial(long usuarioId) {
        usuarios.findById(usuarioId).orElseThrow(SaldoInicialService::sesionInvalida);
        return new Historial(usuarioId, registros.historial(usuarioId));
    }

    @Transactional
    public ConfirmacionAjuste ajustar(long usuarioId, AjusteSaldoInicialRequest datos) {
        bloquearUsuario(usuarioId);
        var saldo = registros.buscar(usuarioId).orElseThrow(() -> conflicto("Registra el saldo inicial primero"));
        String clave = clavePorUsuario(usuarioId, datos.claveIdempotencia());
        // La repetición se verifica antes de comparar con el monto vigente: el ajuste original
        // puede haber sido seguido de otros ajustes válidos.
        Ajuste previo = registros.buscarAjuste(usuarioId, clave).orElse(null);
        if (previo != null) {
            if (previo.montoNuevo().compareTo(datos.montoNuevo()) != 0 || !previo.motivo().equals(datos.motivo())) {
                throw conflicto("La clave ya corresponde a otra solicitud");
            }
            return new ConfirmacionAjuste(usuarioId, previo);
        }
        if (saldo.monto().compareTo(datos.montoNuevo()) == 0) throw conflicto("El monto no cambió");
        // La fecha de referencia no se modifica. Se permite que el saldo disponible calculado
        // sea negativo tras corregir un dato inicial erróneo (no es un gasto nuevo).
        registros.actualizar(usuarioId, saldo.id(), datos.montoNuevo());
        registros.registrarAjuste(saldo.id(), usuarioId, saldo.monto(), datos.montoNuevo(),
                datos.motivo(), LocalDateTime.now(ZONA), clave);
        return new ConfirmacionAjuste(usuarioId, registros.buscarAjuste(usuarioId, clave).orElseThrow());
    }

    private SaldoInicialResponse respuesta(User usuario, LocalDateTime ahora) {
        var registro = registros.buscar(usuario.getId()).orElse(null);
        var disponible = disponibles.calcular(usuario.getId(), ahora);
        return new SaldoInicialResponse(usuario.getId(), usuario.getName(),
                registro == null ? null : registro.monto(), disponible.fechaReferencia(), disponible.monto(),
                registro == null ? null : registro.fechaHora());
    }

    private User bloquearUsuario(long usuarioId) {
        // Mismo bloqueo que Perfil/Auth. Serializa registro y ajustes incluso sin saldo previo.
        return usuarios.findByIdForUpdate(usuarioId).orElseThrow(SaldoInicialService::sesionInvalida);
    }

    private static String clavePorUsuario(long usuarioId, String clave) {
        // Índice UNIQUE global de 64 caracteres. Una misma clave de cliente puede utilizarse
        // en cuentas diferentes sin colisión ni exposición de información ajena.
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((usuarioId + ":" + clave).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static ResponseStatusException sesionInvalida() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario autenticado no encontrado");
    }
    private static ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}
