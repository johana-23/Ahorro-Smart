package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AdminAuditoriaResponse;
import com.smartahorro.smart_ahorro_api.dto.PaginaAdministrativa;
import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.repository.AuditoriaAccesoRepository;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuditoriaService {
    private final AuditoriaAccesoRepository auditoria;

    public AdminAuditoriaService(AuditoriaAccesoRepository auditoria) {
        this.auditoria = auditoria;
    }

    /** Fechas UTC inclusivas; no se admiten cambios de registros desde este servicio. */
    @Transactional(readOnly = true)
    public PaginaAdministrativa<AdminAuditoriaResponse> listar(Long actorId, String accion,
            String objetivoTipo, Long objetivoId, LocalDateTime desde, LocalDateTime hasta,
            String resultado, int pagina, int tamano) {
        if ((actorId != null && actorId <= 0) || (objetivoId != null && objetivoId <= 0)
                || (desde != null && hasta != null && desde.isAfter(hasta))
                || !fechaValida(desde) || !fechaValida(hasta)
                || pagina < 1 || tamano < 1 || tamano > 100
                || (long) (pagina - 1) * tamano > Integer.MAX_VALUE) {
            throw invalido();
        }
        String a = codigo(accion, 60);
        String t = codigo(objetivoTipo, 40);
        String r = codigo(resultado, 20);
        var encontrados = auditoria.buscar(actorId, a, t, objetivoId, desde, hasta, r,
                PageRequest.of(pagina - 1, tamano));
        return new PaginaAdministrativa<>(encontrados.getContent().stream()
                .map(AdminAuditoriaService::respuesta).toList(), pagina, tamano, encontrados.getTotalElements());
    }

    private static boolean fechaValida(LocalDateTime fecha) {
        return fecha == null || (fecha.getYear() >= 1000 && fecha.getYear() <= 9999);
    }

    private static String codigo(String valor, int max) {
        if (valor == null || valor.isBlank()) return "";
        String codigo = valor.strip().toUpperCase(Locale.ROOT);
        if (codigo.length() > max || !codigo.matches("[A-Z][A-Z0-9_]*")) throw invalido();
        return codigo;
    }

    private static AdminAuditoriaResponse respuesta(AuditoriaAcceso evento) {
        return new AdminAuditoriaResponse(evento.getId(), evento.getActorId(), evento.getAccion(),
                evento.getObjetivoTipo(), evento.getObjetivoId(), evento.getAntes(), evento.getDespues(),
                evento.getMotivo(), evento.getFecha(), evento.getOrigen(), evento.getResultado());
    }

    private static AdministracionException invalido() {
        return new AdministracionException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Filtros o paginacion invalidos");
    }
}
