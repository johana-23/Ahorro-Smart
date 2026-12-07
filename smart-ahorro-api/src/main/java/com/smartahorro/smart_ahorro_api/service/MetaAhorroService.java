package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroResponse;
import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.MovimientoConfirmacionResponse;
import com.smartahorro.smart_ahorro_api.repository.AporteMetaRepository;
import com.smartahorro.smart_ahorro_api.dto.PaginaResponse;
import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class MetaAhorroService {
    private final MetaAhorroRepository metas;

    private final AporteMetaRepository aportes;
    private final MovimientoFinancieroService finanzas;
    private final IdempotenciaMovimientoService idempotencia;
    private final AlertasAhorroService alertas;

    public MetaAhorroService(MetaAhorroRepository metas, AporteMetaRepository aportes,
            MovimientoFinancieroService finanzas, IdempotenciaMovimientoService idempotencia,
            AlertasAhorroService alertas) {
        this.metas = metas;
        this.aportes = aportes;
        this.finanzas = finanzas;
        this.idempotencia = idempotencia;
        this.alertas = alertas;
    }

    private record Datos(String nombre, BigDecimal objetivo, int plazo) {}

    private Datos datos(MetaAhorroRequest request) {
        String nombre = MovimientoFinancieroService.texto(request.nombreMeta(), 100);
        BigDecimal objetivo = MovimientoFinancieroService.monto(request.montoObjetivo());
        Integer plazo = request.plazoMeses();
        if (plazo == null || plazo < 1 || plazo > 120) {
            throw MovimientoException.invalido("El plazo debe ser de 1 a 120 meses.");
        }
        return new Datos(nombre, objetivo, plazo);
    }

    private BigDecimal ahorroInicial(String valor) {
        if (valor == null) return BigDecimal.ZERO.setScale(2);
        if (!valor.matches("[0-9]{1,10}(\\.[0-9]{1,2})?")) {
            throw MovimientoException.invalido("Ahorro inicial inválido.");
        }
        return new BigDecimal(valor).setScale(2);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse registrar(long usuario, MetaAhorroRequest request) {
        finanzas.bloquear(usuario);
        var ahora = MovimientoFinancieroService.ahora();
        var datos = datos(request);
        BigDecimal inicial = ahorroInicial(request.montoInicial());
        if (inicial.compareTo(datos.objetivo()) > 0) {
            throw MovimientoException.invalido("El ahorro inicial no puede superar el objetivo.");
        }
        String clave = idempotencia.clave(request.claveIdempotencia());
        String hash = idempotencia.hash("meta", datos.nombre(), datos.objetivo().toPlainString(),
                datos.plazo(), inicial.toPlainString());
        var repetida = idempotencia.repetida(usuario, clave, "meta", hash);
        if (repetida.isPresent()) return repetida.get();

        var meta = metas.saveAndFlush(new MetaAhorro(usuario, datos.nombre(), datos.objetivo(),
                inicial, ahora.toLocalDate(), datos.plazo()));
        if (inicial.signum() > 0) aportes.registrarSaldoInicial(meta.getId(), inicial, ahora);
        alertas.evaluarProgreso(usuario, meta.getId());
        return idempotencia.confirmar(usuario, clave, "meta", hash, meta.getId(), ahora);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MetaAhorroResponse actualizar(long usuario, long id, MetaAhorroRequest request) {
        finanzas.bloquear(usuario);
        var meta = propia(usuario, id);
        if (request.montoInicial() != null || request.claveIdempotencia() != null) {
            throw MovimientoException.invalido("El ahorro inicial y la clave de creación no se modifican en esta operación.");
        }
        var datos = datos(request);
        if (!"en_progreso".equals(meta.getEstadoMeta())) {
            throw MovimientoException.conflicto("META_NO_ACTIVA", "Solo se pueden editar metas en progreso.");
        }
        boolean cambiaCondiciones = datos.objetivo().compareTo(meta.getMontoObjetivo()) != 0
                || datos.plazo() != meta.getPlazoMeses();
        if (cambiaCondiciones) {
            if (datos.objetivo().compareTo(meta.getMontoActual()) < 0) {
                throw MovimientoException.conflicto("OBJETIVO_INFERIOR_RESERVA", "El objetivo no puede ser inferior al ahorro reservado.");
            }
            if (metas.contarPlanesActivos(id) > 0) {
                throw MovimientoException.conflicto("PLAN_ACTIVO", "El cambio requiere revisar y versionar el plan activo.");
            }
            if (meta.getFechaInicio().plusMonths(datos.plazo()).isBefore(MovimientoFinancieroService.ahora().toLocalDate())) {
                throw MovimientoException.invalido("La nueva fecha límite no puede quedar en el pasado.");
            }
        }
        meta.actualizarDatos(datos.nombre(), datos.objetivo(), datos.plazo());
        metas.saveAndFlush(meta);
        alertas.evaluarProgreso(usuario, meta.getId());
        return respuesta(meta);
    }

    private MetaAhorro propia(long usuario, long id) {
        return metas.findByIdAndUsuarioId(id, usuario).orElseThrow(() ->
                new MovimientoException(HttpStatus.NOT_FOUND, "NOT_FOUND", "La meta no existe."));
    }

    @Transactional(readOnly = true)
    public PaginaResponse<MetaAhorroResponse> listar(long usuario, int page, int size) {
        return PaginaResponse.desde(usuario, metas.findByUsuarioIdOrderByIdDesc(
                usuario, MovimientoFinancieroService.pagina(page, size)).map(this::respuesta));
    }

    @Transactional(readOnly = true)
    public MetaAhorroResponse consultar(long usuario, long id) {
        return respuesta(propia(usuario, id));
    }

    private MetaAhorroResponse respuesta(MetaAhorro meta) {
        BigDecimal actual = meta.getMontoActual();
        BigDecimal objetivo = meta.getMontoObjetivo();
        BigDecimal pendiente = objetivo.subtract(actual).max(BigDecimal.ZERO);
        return new MetaAhorroResponse(meta.getUsuarioId(), meta.getId(), meta.getNombreMeta(),
                actual.toPlainString(), objetivo.toPlainString(), pendiente.setScale(2).toPlainString(),
                meta.getFechaInicio(), meta.getPlazoMeses(), meta.getFechaLimite(),
                meta.getEstadoMeta(), meta.getProgreso(),
                meta.getImagen() != null && !meta.getImagen().isBlank());
    }
}
