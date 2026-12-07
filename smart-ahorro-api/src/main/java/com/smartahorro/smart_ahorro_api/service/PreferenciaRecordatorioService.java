package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.PreferenciaRecordatorioRequest;
import com.smartahorro.smart_ahorro_api.dto.PreferenciaRecordatorioResponse;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.PreferenciaRecordatorioRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PreferenciaRecordatorioService {
    private static final Set<String> FRECUENCIAS = Set.of("diaria", "semanal", "mensual");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private final PreferenciaRecordatorioRepository preferencias;
    private final UserRepository usuarios;
    private final MovimientoFinancieroService finanzas;

    public PreferenciaRecordatorioService(PreferenciaRecordatorioRepository preferencias,
            UserRepository usuarios, MovimientoFinancieroService finanzas) {
        this.preferencias = preferencias;
        this.usuarios = usuarios;
        this.finanzas = finanzas;
    }

    @Transactional(readOnly = true)
    public PreferenciaRecordatorioResponse consultar(long usuario) {
        if (!usuarios.existsById(usuario)) {
            throw new MovimientoException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Sesión inválida.");
        }
        // Sin fila: sugerir los valores por defecto del SQL, pero no programar avisos sin configuración.
        return preferencias.consultar(usuario).map(this::respuesta).orElseGet(() ->
                new PreferenciaRecordatorioResponse(usuario, false, false, "semanal", "09:00", null));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PreferenciaRecordatorioResponse actualizar(long usuario, PreferenciaRecordatorioRequest datos) {
        if (datos == null || datos.habilitado() == null || datos.frecuencia() == null
                || !FRECUENCIAS.contains(datos.frecuencia()) || datos.horaPreferida() == null
                || !datos.horaPreferida().matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")) {
            throw MovimientoException.invalido("Configura la activación, frecuencia y hora (HH:mm) de los recordatorios.");
        }
        LocalTime hora = LocalTime.parse(datos.horaPreferida());
        finanzas.bloquear(usuario);
        var anterior = preferencias.consultar(usuario);
        if (anterior.isPresent()) {
            var p = anterior.get();
            if (p.habilitado() == datos.habilitado() && p.frecuencia().equals(datos.frecuencia())
                    && p.horaPreferida().equals(hora)) return respuesta(p);
        }
        preferencias.guardar(usuario, datos.habilitado(), datos.frecuencia(), hora, anterior.isEmpty());
        return respuesta(preferencias.consultar(usuario).orElseThrow());
    }

    private PreferenciaRecordatorioResponse respuesta(PreferenciaRecordatorioRepository.Preferencia p) {
        return new PreferenciaRecordatorioResponse(p.usuarioId(), true, p.habilitado(),
                p.frecuencia(), p.horaPreferida().format(HORA), p.fechaUltimaGeneracion());
    }
}
