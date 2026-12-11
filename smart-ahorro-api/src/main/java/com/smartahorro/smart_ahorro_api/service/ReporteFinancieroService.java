package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.ReporteResponse;
import com.smartahorro.smart_ahorro_api.dto.FiltroHistorial;
import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse;
import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
import com.smartahorro.smart_ahorro_api.dto.RegistroHistorialResponse.Fuente;
import com.smartahorro.smart_ahorro_api.repository.HistorialFinancieroRepository;
import java.util.Comparator;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.AnalisisPeriodoRepository.MesMovimiento;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReporteFinancieroService {
    public static final int MAX_MESES = 120;
    private static final BigDecimal CERO = new BigDecimal("0.00");
    private static final MesMovimiento VACIO = new MesMovimiento(0, CERO, 0);
    private final AnalisisFinancieroService analisis;
    private final ReporteAhorroService ahorro;
    private final HistorialFinancieroService historial;
    private final HistorialFinancieroRepository registros;

    public ReporteFinancieroService(AnalisisFinancieroService analisis, ReporteAhorroService ahorro, HistorialFinancieroService historial, HistorialFinancieroRepository registros) {
        this.analisis = analisis;
        this.ahorro = ahorro;
        this.historial = historial;
        this.registros = registros;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteResponse consultar(long usuarioId, LocalDate inicio, LocalDate fin) {
        return consultar(usuarioId, inicio, fin, MovimientoFinancieroService.ahora());
    }

    /** El instante explícito es interno, no un parámetro de la futura API REST. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteResponse consultar(long usuarioId, LocalDate inicio, LocalDate fin, LocalDateTime ahora) {
        return consultar(usuarioId,inicio,fin,FiltroHistorial.todos(),ahora);
    }
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteResponse consultarFiltrado(long usuarioId, LocalDate inicio, LocalDate fin, FiltroHistorial filtros) {
        return consultar(usuarioId,inicio,fin,filtros,MovimientoFinancieroService.ahora());
    }
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReporteResponse consultar(long usuarioId, LocalDate inicio, LocalDate fin, FiltroHistorial filtros, LocalDateTime ahora) {
        if (usuarioId <= 0 || ahora == null || filtros==null) {
            throw MovimientoException.invalido("Consulta de reporte inválida.");
        }
        ahora = ahora.truncatedTo(ChronoUnit.MICROS);
        LocalDate hoy = ahora.toLocalDate();
        if (inicio == null && fin == null) {
            inicio = hoy.withDayOfMonth(1).minusMonths(5);
            fin = hoy;
        }
        if (inicio == null || fin == null || inicio.isAfter(fin) || fin.isAfter(hoy)
                || inicio.getYear() < 1000 || fin.getYear() > 9999) {
            throw MovimientoException.invalido("Indica ambas fechas, en orden y sin fechas futuras.");
        }
        YearMonth primero = YearMonth.from(inicio), ultimo = YearMonth.from(fin);
        if (ChronoUnit.MONTHS.between(primero, ultimo) + 1 > MAX_MESES) {
            throw MovimientoException.invalido("El reporte gráfico admite hasta 120 meses calendario. Reduce el período.");
        }
        var resumen = analisis.analizarPeriodo(usuarioId, inicio, fin, ahora);
        var corteReporte=resumen.cortePeriodo();
        var grupos=registros.agruparReporte(usuarioId,inicio,corteReporte,filtros);
        var ingresos=new HashMap<YearMonth,MesMovimiento>();
        var gastos=new HashMap<YearMonth,MesMovimiento>();
        var cats=new HashMap<Long,CategoriaAcumulada>();
        BigDecimal ti=CERO,tg=CERO,fijos=CERO,variables=CERO,sinClasificar=CERO;
        long ci=0,cg=0,cs=0,sinHora=0;
        for(var g:grupos){
            sinHora+=g.sinHora();
            var mapa=g.fuente()==Fuente.INGRESO?ingresos:gastos;
            var mes=YearMonth.of(g.mes()/100,g.mes()%100);
            mapa.merge(mes,new MesMovimiento(g.mes(),g.monto(),g.cantidad()),(a,b)->new MesMovimiento(a.mes(),a.total().add(b.total()),a.cantidad()+b.cantidad()));
            if(g.fuente()==Fuente.INGRESO){ti=ti.add(g.monto());ci+=g.cantidad();}
            else {
                tg=tg.add(g.monto());cg+=g.cantidad();
                if("fijo".equals(g.tipoGasto())) fijos=fijos.add(g.monto());
                if("variable".equals(g.tipoGasto())) variables=variables.add(g.monto());
                if(g.categoriaId()==null){sinClasificar=sinClasificar.add(g.monto());cs+=g.cantidad();}
                cats.computeIfAbsent(g.categoriaId(),k->new CategoriaAcumulada(g.categoriaId(),g.categoria())).agregar(g);
            }
        }
        var estado=ci==0?(cg==0?EstadoDatos.SIN_MOVIMIENTOS:EstadoDatos.SOLO_GASTOS):(cg==0?EstadoDatos.SOLO_INGRESOS:EstadoDatos.CON_MOVIMIENTOS);
        resumen=new AnalisisFinancieroResponse(resumen.usuarioId(),resumen.moneda(),resumen.zonaHoraria(),inicio,fin,corteReporte,
                resumen.incluyeDiaEnCurso(),ti,tg,ti.subtract(tg),ci,cg,fijos,variables,porcentaje(variables,tg),sinClasificar,cs,sinHora,estado,resumen.contextoActual());
        List<ReporteResponse.Mes> meses = new ArrayList<>();
        for (YearMonth mes = primero; !mes.isAfter(ultimo); mes = mes.plusMonths(1)) {
            LocalDate desde = mes.equals(primero) ? inicio : mes.atDay(1);
            LocalDate hasta = mes.equals(ultimo) ? fin : mes.atEndOfMonth();
            LocalDateTime corte = mes.equals(ultimo) ? resumen.cortePeriodo()
                    : hasta.atTime(23, 59, 59, 999999000);
            boolean parcial = !desde.equals(mes.atDay(1)) || !hasta.equals(mes.atEndOfMonth())
                    || hasta.equals(hoy);
            var i = ingresos.getOrDefault(mes, VACIO);
            var g = gastos.getOrDefault(mes, VACIO);
            meses.add(new ReporteResponse.Mes(mes.toString(), desde, hasta, corte, parcial,
                    i.total(), g.total(), i.total().subtract(g.total()), i.cantidad(), g.cantidad()));
        }
        final BigDecimal totalGastos=tg;
        var categorias=cats.values().stream().sorted(Comparator.comparing((CategoriaAcumulada v)->v.total).reversed()
                .thenComparing(v->v.id,Comparator.nullsLast(Comparator.naturalOrder())))
                .map(v->new ReporteResponse.Categoria(v.id,v.nombre,v.total,v.cantidad,porcentaje(v.total,totalGastos),v.fijos,v.variables)).toList();
        return new ReporteResponse(resumen, meses, categorias,
                ahorro.consultar(resumen,filtros,registros.agruparAhorro(usuarioId,inicio,corteReporte,filtros)),filtros,registros.opciones(usuarioId));
    }

    public record Exportacion(ReporteResponse reporte, com.smartahorro.smart_ahorro_api.dto.HistorialResponse historial) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Exportacion exportar(long usuario, LocalDate inicio, LocalDate fin) {
        return exportar(usuario,inicio,fin,FiltroHistorial.todos());
    }
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Exportacion exportar(long usuario, LocalDate inicio, LocalDate fin, FiltroHistorial filtros) {
        var ahora = MovimientoFinancieroService.ahora();
        var reporte = consultar(usuario, inicio, fin, filtros, ahora);
        var resumen = reporte.resumen();
        if ((long) reporte.ahorro().metas().size() + reporte.ahorro().planes().size() > 500) {
            throw MovimientoException.invalido("La exportación admite hasta 500 metas y versiones de planes en conjunto.");
        }
        var detalle = historial.exportar(usuario, resumen.inicio(), resumen.fin(),
                filtros, ahora);
        return new Exportacion(reporte, detalle);
    }

    private static final class CategoriaAcumulada {
        final Long id; final String nombre;
        BigDecimal total=CERO,fijos=CERO,variables=CERO; long cantidad;
        CategoriaAcumulada(Long id,String nombre){this.id=id;this.nombre=nombre;}
        void agregar(HistorialFinancieroRepository.GrupoReporte g){
            total=total.add(g.monto());cantidad+=g.cantidad();
            if("fijo".equals(g.tipoGasto())) fijos=fijos.add(g.monto());
            if("variable".equals(g.tipoGasto())) variables=variables.add(g.monto());
        }
    }

    private static BigDecimal porcentaje(BigDecimal monto, BigDecimal total) {
        return total.signum() <= 0 ? null : monto.multiply(BigDecimal.valueOf(100))
                .divide(total, 1, RoundingMode.HALF_UP);
    }
}
