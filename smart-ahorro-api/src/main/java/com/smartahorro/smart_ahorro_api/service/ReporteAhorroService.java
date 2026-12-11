package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse;
import com.smartahorro.smart_ahorro_api.dto.FiltroHistorial;
import com.smartahorro.smart_ahorro_api.dto.ReporteAhorroResponse;
import com.smartahorro.smart_ahorro_api.dto.ReporteAhorroResponse.*;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.ReporteAhorroRepository;
import com.smartahorro.smart_ahorro_api.repository.ReporteAhorroRepository.GrupoAporte;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReporteAhorroService {
    private static final BigDecimal CERO = new BigDecimal("0.00");
    private final MetaAhorroRepository metas;
    private final PlanAhorroRepository planes;
    private final ReporteAhorroRepository aportes;
    public ReporteAhorroService(MetaAhorroRepository metas, PlanAhorroRepository planes,
            ReporteAhorroRepository aportes) {
        this.metas=metas; this.planes=planes; this.aportes=aportes;
    }

    /** Uso interno por ReporteFinancieroService: mismo usuario, período y transacción. */
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    public ReporteAhorroResponse consultar(AnalisisFinancieroResponse resumen) {
        return consultar(resumen,FiltroHistorial.todos(),aportes.agruparAportes(resumen.usuarioId(),resumen.inicio(),resumen.cortePeriodo()));
    }
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    public ReporteAhorroResponse consultar(AnalisisFinancieroResponse resumen,FiltroHistorial filtros,List<GrupoAporte> grupos) {
        long usuario=resumen.usuarioId();
        var inicio=resumen.inicio(); var fin=resumen.fin(); var corte=resumen.cortePeriodo();
        var ahora=resumen.contextoActual().consultadoEn();
        var total=new Acumulador();
        Map<Long,Acumulador> porMeta=new HashMap<>();
        for (var grupo:grupos) {
            total.agregar(grupo);
            porMeta.computeIfAbsent(grupo.metaId(),k->new Acumulador()).agregar(grupo);
        }
        BigDecimal reserva=CERO, canceladas=CERO;
        long activas=0,cumplidas=0,canceladasCantidad=0;
        List<Meta> detalleMetas=new ArrayList<>();
        var propias=metas.findByUsuarioId(usuario).stream()
                .sorted(Comparator.comparing(m->m.getId())).toList();
        for (var m:propias) {
            reserva=reserva.add(m.getMontoActual());
            switch(m.getEstadoMeta()) {
                case "en_progreso" -> activas++;
                case "cumplida" -> cumplidas++;
                case "cancelada" -> { canceladasCantidad++; canceladas=canceladas.add(m.getMontoActual()); }
                default -> throw new IllegalStateException("Estado de meta no reconocido");
            }
            if ((!filtros.metas().isEmpty()&&!filtros.metas().contains(m.getId()))
                    || (!filtros.estadosMeta().isEmpty()&&!filtros.estadosMeta().contains(m.getEstadoMeta()))) continue;
            detalleMetas.add(new Meta(m.getId(),m.getNombreMeta(),m.getEstadoMeta(),m.getFechaInicio(),
                    m.getFechaLimite(),m.getMontoObjetivo(),m.getMontoActual(),m.getProgreso(),
                    "cancelada".equals(m.getEstadoMeta()) ? null : m.getMontoObjetivo().subtract(m.getMontoActual()).max(CERO),
                    porMeta.getOrDefault(m.getId(),new Acumulador()).resultado()));
        }
        Map<Long,CuotasPeriodo> cuotas=new HashMap<>();
        for (var c:planes.resumirCuotasReporte(usuario,inicio,fin,ahora)) {
            cuotas.put(c.planId(),new CuotasPeriodo(c.cantidad(),c.programado(),c.credito(),c.pendiente(),
                    c.vencidasActivas(),c.pendienteVencidoActivo()));
        }
        var vacias=new CuotasPeriodo(0,CERO,CERO,CERO,0,CERO);
        var idsMetas=detalleMetas.stream().map(Meta::id).collect(java.util.stream.Collectors.toSet());
        List<Plan> detallePlanes=planes.listarPorUsuario(usuario).stream()
                .filter(p->idsMetas.contains(p.metaId()))
                .filter(p->filtros.estadosPlan().isEmpty()||filtros.estadosPlan().contains(p.estado()))
                .map(p->new Plan(p.id(),p.metaId(),p.estado(),p.fechaInicio(),p.fechaFin(),p.frecuencia(),
                        p.montoAporte(),cuotas.getOrDefault(p.id(),vacias))).toList();
        return new ReporteAhorroResponse(inicio,fin,corte,ahora,
                new ReservaActual(reserva,canceladas,activas,cumplidas,canceladasCantidad),
                total.resultado(),detalleMetas,detallePlanes);
    }

    private static final class Acumulador {
        long cantidad,inconsistentes;
        BigDecimal nuevos=CERO,devoluciones=CERO,neto=CERO,declarada=CERO;
        final Map<String,TipoMovimiento> tipos=new TreeMap<>();
        void agregar(GrupoAporte g) {
            cantidad+=g.cantidad();
            tipos.merge(g.tipo(),new TipoMovimiento(g.tipo(),g.cantidad(),g.monto()),
                    (a,b)->new TipoMovimiento(a.tipo(),a.cantidad()+b.cantidad(),a.montoBruto().add(b.montoBruto())));
            if ("normal".equals(g.tipo())) nuevos=nuevos.add(g.monto());
            if ("devolucion".equals(g.tipo())) devoluciones=devoluciones.add(g.monto());
            try {
                // El monto unitario recupera el signo sin imponer el máximo de un aporte individual a una suma.
                var signo=ReglasAportes.efectosParaReporte(g.tipo(),g.tipoOrigen());
                neto=neto.add(g.monto().multiply(signo.nuevosNetos()));
                declarada=declarada.add(g.monto().multiply(signo.inicial()));
            } catch (MovimientoException ex) { inconsistentes+=g.cantidad(); }
        }
        Movimientos resultado() {
            return new Movimientos(cantidad,nuevos,devoluciones,inconsistentes==0?neto.setScale(2):null,
                    inconsistentes==0?declarada.setScale(2):null,inconsistentes,List.copyOf(tipos.values()));
        }
    }
}
