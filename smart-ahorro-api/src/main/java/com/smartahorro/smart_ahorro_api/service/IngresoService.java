package com.smartahorro.smart_ahorro_api.service;
import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.entity.Ingreso;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.IngresoRepository;
import java.math.BigDecimal;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService.*;
@Service
public class IngresoService {
    private final IngresoRepository repo;
    private final MovimientoFinancieroService finanzas;
    private final IdempotenciaMovimientoService idempotencia;

    public IngresoService(IngresoRepository repo, MovimientoFinancieroService finanzas, IdempotenciaMovimientoService idempotencia) {
        this.repo=repo;this.finanzas=finanzas;this.idempotencia=idempotencia;
    }
    private record Datos(BigDecimal monto, LocalDate fecha, LocalTime hora, String descripcion, String origen) {
        Movimiento movimiento() { return new Movimiento(monto,fecha,hora,false); }
    }
    private Datos datos(IngresoRequest d,LocalDateTime ahora) {
        validarMomento(d.fechaIngreso(),d.horaIngreso(),ahora);

        return new Datos(monto(d.monto()),d.fechaIngreso(),d.horaIngreso(),texto(d.descripcion(),200),MovimientoFinancieroService.texto(d.origenIngreso(),100));
    }
    private Ingreso propio(long usuario,long id) { return repo.findByIdAndUsuarioId(id,usuario).orElseThrow(MovimientoException::noEncontrado); }
    private Movimiento movimiento(Ingreso m) { return new Movimiento(m.getMonto(),m.getFechaIngreso(),m.getHoraIngreso(),false); }
    private IngresoResponse respuesta(Ingreso m) { return new IngresoResponse(m.getUsuarioId(),m.getId(),m.getMonto().toPlainString(),m.getFechaIngreso(),m.getHoraIngreso(),m.getDescripcion(),m.getOrigenIngreso()); }
    @Transactional(readOnly=true)
    public PaginaResponse<IngresoResponse> listar(long usuario,int page,int size) {
        return PaginaResponse.desde(usuario,repo.findByUsuarioIdOrderByFechaIngresoDescHoraIngresoDescIdDesc(usuario,pagina(page,size)).map(this::respuesta));
    }
    @Transactional(readOnly=true)
    public IngresoResponse consultar(long usuario,long id) { return respuesta(propio(usuario,id)); }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse registrar(long usuario,IngresoRequest d) {
        finanzas.bloquear(usuario);
        var ahora=ahora(); var n=datos(d,ahora); var clave=idempotencia.clave(d.claveIdempotencia());
        var hash=idempotencia.hash("ingreso",n.monto().toPlainString(),n.fecha(),n.hora(),n.descripcion(),n.origen());
        var repetida=idempotencia.repetida(usuario,clave,"ingreso",hash);
        if(repetida.isPresent()) return repetida.get();

        var estado=finanzas.estado(usuario,ahora);

        var m=repo.saveAndFlush(new Ingreso(usuario,n.monto(),n.fecha(),n.hora(),n.descripcion(),n.origen()));
        finanzas.verificarResultado(usuario,estado,null,n.movimiento(),false);
        return idempotencia.confirmar(usuario,clave,"ingreso",hash,m.getId(),ahora);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public IngresoResponse actualizar(long usuario,long id,IngresoRequest d) {
        finanzas.bloquear(usuario);
        var m=propio(usuario,id); var ahora=ahora(); var estado=finanzas.estado(usuario,ahora);
        if(d.claveIdempotencia()!=null) throw MovimientoException.invalido("La clave de creación no corresponde a una actualización.");
        // Aclaración aislada: únicamente completar una hora que realmente faltaba.
        if(d.monto()==null && d.fechaIngreso()==null && d.descripcion()==null && d.origenIngreso()==null) {
            if(m.getHoraIngreso()!=null) {
                if(m.getHoraIngreso().equals(d.horaIngreso())) return respuesta(m);
                throw MovimientoException.invalido("El movimiento ya tiene una hora registrada.");
            }
            validarMomento(m.getFechaIngreso(),d.horaIngreso(),ahora);
            m.aclararHora(d.horaIngreso()); repo.saveAndFlush(m);
            finanzas.verificarResultado(usuario,estado,null,null,true);
            return respuesta(m);
        }
        var n=datos(d,ahora);
        var anterior=movimiento(m);
        finanzas.validarCambio(estado,anterior,n.movimiento());
        m.actualizar(n.monto(),n.fecha(),n.hora(),n.descripcion(),n.origen()); repo.saveAndFlush(m);
        finanzas.verificarResultado(usuario,estado,anterior,n.movimiento(),false);
        return respuesta(m);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void eliminar(long usuario,long id) {
        finanzas.bloquear(usuario);
        var m=propio(usuario,id); var estado=finanzas.estado(usuario,ahora());
        var anterior=movimiento(m);
        finanzas.validarCambio(estado,anterior,null);
        repo.delete(m); repo.flush(); finanzas.verificarResultado(usuario,estado,anterior,null,false);
    }
}
