package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.NotificacionResponse;
import com.smartahorro.smart_ahorro_api.dto.PaginaResponse;
import com.smartahorro.smart_ahorro_api.entity.Notificacion;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.NotificacionRepository;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificacionService {
    private static final Set<String> TIPOS = Set.of("recordatorio", "progreso", "alerta", "meta_alcanzada");
    private static final Set<String> ESTADOS = Set.of("leida", "no_leida");
    private final NotificacionRepository repo;
    private final MovimientoFinancieroService finanzas;

    public NotificacionService(NotificacionRepository repo, MovimientoFinancieroService finanzas) {
        this.repo = repo;
        this.finanzas = finanzas;
    }

    private NotificacionResponse respuesta(Notificacion n) {
        return new NotificacionResponse(n.getUsuarioId(), n.getId(), n.getMensaje(),
                n.getTipoNotificacion(), n.getFechaEnvio(), n.getEstado());
    }

    @Transactional(readOnly = true)
    public PaginaResponse<NotificacionResponse> listar(long usuario, String estado, int pagina, int tamano) {
        var p = MovimientoFinancieroService.pagina(pagina, tamano);
        if (estado != null && !ESTADOS.contains(estado)) {
            throw MovimientoException.invalido("Estado de notificación inválido.");
        }
        var resultado = estado == null
                ? repo.findByUsuarioIdOrderByFechaEnvioDescIdDesc(usuario, p)
                : repo.findByUsuarioIdAndEstadoOrderByFechaEnvioDescIdDesc(usuario, estado, p);
        return PaginaResponse.desde(usuario, resultado.map(this::respuesta));
    }

    @Transactional(readOnly = true)
    public long contarNoLeidas(long usuario) {
        return repo.countByUsuarioIdAndEstado(usuario, "no_leida");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public NotificacionResponse marcarLeida(long usuario, long id) {
        finanzas.bloquear(usuario);
        var n = repo.findByIdAndUsuarioId(id, usuario).orElseThrow(() ->
                new MovimientoException(HttpStatus.NOT_FOUND, "NOT_FOUND", "La notificación no existe."));
        if (!"leida".equals(n.getEstado())) {
            n.marcarLeida();
            repo.saveAndFlush(n);
        }
        return respuesta(n);
    }

    /** Uso interno: la clave identifica un evento de negocio, no una petición del navegador.
     * Los generadores deben emplear claves estables y el mismo bloqueo por usuario.
     * Un evento ya emitido conserva su mensaje, fecha y estado de lectura.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public NotificacionResponse registrarEvento(long usuario, String tipo, String mensaje, String clave) {
        if (tipo == null || !TIPOS.contains(tipo)) {
            throw MovimientoException.invalido("Tipo de notificación inválido.");
        }
        String texto = MovimientoFinancieroService.texto(mensaje, 2000);
        if (clave == null || !clave.matches("[a-z0-9:_-]{1,120}")) {
            throw MovimientoException.invalido("Clave de evento inválida.");
        }
        finanzas.bloquear(usuario);
        var existente = repo.findByUsuarioIdAndClaveDeduplicacion(usuario, clave);
        if (existente.isPresent()) {
            var n = existente.get();
            if (!tipo.equals(n.getTipoNotificacion())) {
                throw MovimientoException.conflicto("NOTIFICACION_CLAVE_CONFLICTO", "La clave corresponde a otro tipo de notificación.");
            }
            return respuesta(n);
        }
        var ahora = MovimientoFinancieroService.ahora().truncatedTo(ChronoUnit.SECONDS);
        return respuesta(repo.saveAndFlush(new Notificacion(usuario, texto, tipo, ahora, clave)));
    }
}
