package com.smartahorro.smart_ahorro_api.service;
import com.smartahorro.smart_ahorro_api.dto.*;
import com.smartahorro.smart_ahorro_api.entity.Gasto;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.GastoRepository;
import java.math.BigDecimal;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.smartahorro.smart_ahorro_api.service.MovimientoFinancieroService.*;
@Service
public class GastoService {
    private final GastoRepository repo;
    private final MovimientoFinancieroService finanzas;
    private final IdempotenciaMovimientoService idempotencia;
    private final CategoriaService categorias;
    public GastoService(GastoRepository repo, MovimientoFinancieroService finanzas, IdempotenciaMovimientoService idempotencia, CategoriaService categorias) {
        this.repo=repo;this.finanzas=finanzas;this.idempotencia=idempotencia;this.categorias=categorias;
    }
    private record Datos(BigDecimal monto, LocalDate fecha, LocalTime hora, String descripcion, String tipo, Long categoria) {
        Movimiento movimiento() { return new Movimiento(monto,fecha,hora,true); }
    }
    private Datos datos(GastoRequest d,LocalDateTime ahora) {
        validarMomento(d.fechaGasto(),d.horaGasto(),ahora);
        if(!"fijo".equals(d.tipoGasto()) && !"variable".equals(d.tipoGasto())) throw MovimientoException.invalido("Tipo de gasto inválido.");
        if(d.categoriaId()==null || d.categoriaId()<=0) throw MovimientoException.invalido("Selecciona una categoría.");
        return new Datos(monto(d.monto()),d.fechaGasto(),d.horaGasto(),texto(d.descripcion(),200),d.tipoGasto(),d.categoriaId());
    }
    private Gasto propio(long usuario,long id) { return repo.findByIdAndUsuarioId(id,usuario).orElseThrow(MovimientoException::noEncontrado); }
    private Movimiento movimiento(Gasto m) { return new Movimiento(m.getMonto(),m.getFechaGasto(),m.getHoraGasto(),true); }
    private GastoResponse respuesta(Gasto m) { return new GastoResponse(m.getUsuarioId(),m.getId(),m.getMonto().toPlainString(),m.getFechaGasto(),m.getHoraGasto(),m.getDescripcion(),m.getTipoGasto(),m.getCategoriaId(),categorias.nombre(m.getCategoriaId())); }
    @Transactional(readOnly=true)
    public PaginaResponse<GastoResponse> listar(long usuario,int page,int size) {
        return PaginaResponse.desde(usuario,repo.findByUsuarioIdOrderByFechaGastoDescHoraGastoDescIdDesc(usuario,pagina(page,size)).map(this::respuesta));
    }
    @Transactional(readOnly=true)
    public GastoResponse consultar(long usuario,long id) { return respuesta(propio(usuario,id)); }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public MovimientoConfirmacionResponse registrar(long usuario,GastoRequest d) {
        finanzas.bloquear(usuario);
        var ahora=ahora(); var n=datos(d,ahora); var clave=idempotencia.clave(d.claveIdempotencia());
        var hash=idempotencia.hash("gasto",n.monto().toPlainString(),n.fecha(),n.hora(),n.descripcion(),n.tipo(),n.categoria());
        var repetida=idempotencia.repetida(usuario,clave,"gasto",hash);
        if(repetida.isPresent()) return repetida.get();
        categorias.validar(n.categoria());
        var estado=finanzas.estado(usuario,ahora);
        finanzas.validarNuevoGasto(estado,n.movimiento());
        var m=repo.saveAndFlush(new Gasto(usuario,n.monto(),n.fecha(),n.hora(),n.descripcion(),n.tipo(),n.categoria()));
        finanzas.verificarResultado(usuario,estado,null,n.movimiento(),false);
        return idempotencia.confirmar(usuario,clave,"gasto",hash,m.getId(),ahora);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public GastoResponse actualizar(long usuario,long id,GastoRequest d) {
        finanzas.bloquear(usuario);
        var m=propio(usuario,id); var ahora=ahora(); var estado=finanzas.estado(usuario,ahora);
        if(d.claveIdempotencia()!=null) throw MovimientoException.invalido("La clave de creación no corresponde a una actualización.");
        // Aclaración aislada: únicamente completar una hora que realmente faltaba.
        if(d.monto()==null && d.fechaGasto()==null && d.descripcion()==null && d.tipoGasto()==null && d.categoriaId()==null) {
            if(m.getHoraGasto()!=null) {
                if(m.getHoraGasto().equals(d.horaGasto())) return respuesta(m);
                throw MovimientoException.invalido("El movimiento ya tiene una hora registrada.");
            }
            validarMomento(m.getFechaGasto(),d.horaGasto(),ahora);
            m.aclararHora(d.horaGasto()); repo.saveAndFlush(m);
            finanzas.verificarResultado(usuario,estado,null,null,true);
            return respuesta(m);
        }
        var n=datos(d,ahora);
        // Una categoria inactiva historica puede conservarse; solo las nuevas asignaciones exigen actividad.
        if(!java.util.Objects.equals(m.getCategoriaId(), n.categoria())) categorias.validar(n.categoria());
        var anterior=movimiento(m);
        finanzas.validarCambio(estado,anterior,n.movimiento());
        m.actualizar(n.monto(),n.fecha(),n.hora(),n.descripcion(),n.tipo(),n.categoria()); repo.saveAndFlush(m);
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
