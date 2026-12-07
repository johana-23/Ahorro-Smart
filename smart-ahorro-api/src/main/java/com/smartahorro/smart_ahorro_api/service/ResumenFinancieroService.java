package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
import com.smartahorro.smart_ahorro_api.dto.ResumenAnalisisResponse;
import com.smartahorro.smart_ahorro_api.dto.ResumenFinancieroIa;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.AnalisisFinancieroRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ResumenFinancieroService {
    private final PatronesConsumoService patrones;
    private final RecomendacionService recomendaciones;
    private final AnalisisFinancieroRepository instantaneas;

    public ResumenFinancieroService(PatronesConsumoService patrones, RecomendacionService recomendaciones,
            AnalisisFinancieroRepository instantaneas) {
        this.patrones = patrones;
        this.recomendaciones = recomendaciones;
        this.instantaneas = instantaneas;
    }

    /** Consulta normal: calcula y recomienda, sin guardar una instantánea ni consumir IA. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ResumenAnalisisResponse consultar(long usuarioId, LocalDate inicio, LocalDate fin) {
        return consultar(usuarioId, inicio, fin, MovimientoFinancieroService.ahora());
    }

    /** Corte compartido con el dashboard; no se acepta desde peticiones HTTP. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ResumenAnalisisResponse consultar(long usuarioId, LocalDate inicio, LocalDate fin, LocalDateTime ahora) {
        var analisis = patrones.analizar(usuarioId, inicio, fin, ahora);
        return new ResumenAnalisisResponse(analisis, recomendaciones.generarRecomendaciones(analisis),
                analisis.resumen().estadoDatos() == EstadoDatos.CON_MOVIMIENTOS);
    }

    /** Identificador local para solicitud_ia y contrato externo separado. Enviar solo resumenIa. */
    public record PreparacionIa(long analisisId, ResumenFinancieroIa resumenIa) {}

    /** Uso interno de IMP-08: invocar en la transacción de reserva de solicitud IA
     * (lectura/escritura y REPEATABLE_READ), después de verificar límites e idempotencia.
     * La reserva y la instantánea deben confirmarse juntas, antes de llamar a OpenAI.
     * Este método no es un endpoint, no reserva cuota y no realiza llamadas externas.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public PreparacionIa registrarParaIa(long usuarioId, LocalDate inicio, LocalDate fin) {
        if (TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("La preparación de IA exige una transacción de escritura");
        }
        var analisis = patrones.analizar(usuarioId, inicio, fin);
        if (analisis.resumen().estadoDatos() != EstadoDatos.CON_MOVIMIENTOS) {
            throw MovimientoException.conflicto("DATOS_INSUFICIENTES_IA",
                    "Verifica los registros de ingresos y gastos antes de solicitar recomendaciones de IA.");
        }
        var resumenIa = ResumenFinancieroIa.desde(analisis);
        long id = instantaneas.registrar(analisis.resumen());
        return new PreparacionIa(id, resumenIa);
    }
}
