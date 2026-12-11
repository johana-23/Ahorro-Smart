package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.FiltroHistorial;
import com.smartahorro.smart_ahorro_api.dto.HistorialResponse;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.HistorialFinancieroRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HistorialFinancieroService {
    private final HistorialFinancieroRepository historial;
    public static final int MAX_EXPORTACION = 500;
    private static final BigDecimal CERO = new BigDecimal("0.00");

    public HistorialFinancieroService(HistorialFinancieroRepository historial) { this.historial = historial; }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HistorialResponse consultar(long usuario, LocalDate inicio, LocalDate fin,
            FiltroHistorial filtros, int pagina, int tamano) {
        return consultar(usuario, inicio, fin, filtros, pagina, tamano, MovimientoFinancieroService.ahora());
    }

    /** Instante de servidor explícito para pruebas y reutilización; no procede de la petición HTTP. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HistorialResponse consultar(long usuario, LocalDate inicio, LocalDate fin,
            FiltroHistorial filtros, int pagina, int tamano, LocalDateTime ahora) {
        return consultarInterno(usuario, inicio, fin, filtros, pagina, tamano, ahora, false);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HistorialResponse exportar(long usuario, LocalDate inicio, LocalDate fin, FiltroHistorial filtros) {
        return exportar(usuario, inicio, fin, filtros, MovimientoFinancieroService.ahora());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HistorialResponse exportar(long usuario, LocalDate inicio, LocalDate fin, FiltroHistorial filtros, LocalDateTime ahora) {
        return consultarInterno(usuario, inicio, fin, filtros, 1, MAX_EXPORTACION, ahora, true);
    }

    private HistorialResponse consultarInterno(long usuario, LocalDate inicio, LocalDate fin,
            FiltroHistorial filtros, int pagina, int tamano, LocalDateTime ahora, boolean exportacion) {
        if (usuario <= 0 || ahora == null || pagina < 1 || tamano < 1 || tamano > (exportacion ? MAX_EXPORTACION : 50)) {
            throw MovimientoException.invalido("Usuario o paginación del historial inválidos.");
        }
        long offset = ((long) pagina - 1) * tamano;
        if (offset > Integer.MAX_VALUE) throw MovimientoException.invalido("Página fuera del rango admitido.");
        ahora = ahora.truncatedTo(ChronoUnit.MICROS);
        LocalDate hoy = ahora.toLocalDate();
        if (inicio == null && fin == null) { inicio = hoy.withDayOfMonth(1); fin = hoy; }
        if (inicio == null || fin == null || inicio.getYear() < 1000 || inicio.isAfter(fin)
                || fin.isAfter(hoy) || fin.getYear() > 9999) {
            throw MovimientoException.invalido("Indica ambas fechas, en orden y sin fechas futuras.");
        }
        if (filtros == null) filtros = FiltroHistorial.todos();
        LocalDateTime corte = fin.equals(hoy) ? ahora : fin.atTime(23,59,59,999999000);
        var grupos = historial.agrupar(usuario, inicio, corte, filtros);
        BigDecimal ingresos=CERO, gastos=CERO, nuevos=CERO, devoluciones=CERO,
                neto=CERO, declarada=CERO, original=null, ajustes=CERO;
        long total=0, ci=0, cg=0, ca=0, inconsistentes=0, caj=0, cp=0, sinHora=0;
        for (var g : grupos) {
            total += g.cantidad(); sinHora += g.sinHora();
            switch (g.fuente()) {
                case INGRESO -> { ingresos=ingresos.add(g.monto()); ci+=g.cantidad(); }
                case GASTO -> { gastos=gastos.add(g.monto()); cg+=g.cantidad(); }
                case SALDO_INICIAL -> original = g.monto();
                case AJUSTE_SALDO_INICIAL -> { ajustes=ajustes.add(g.diferenciaAjustes()); caj+=g.cantidad(); }
                case PLAN -> cp+=g.cantidad();
                case APORTE -> {
                    ca+=g.cantidad();
                    if ("normal".equals(g.tipo())) nuevos=nuevos.add(g.monto());
                    if ("devolucion".equals(g.tipo())) devoluciones=devoluciones.add(g.monto());
                    // Se reutilizan los signos de negocio con monto unitario: el total de un grupo
                    // puede superar el límite monetario de un único aporte.
                    try {
                        var signo=ReglasAportes.efectosParaReporte(g.tipo(),g.tipoAporteOrigen());
                        neto=neto.add(g.monto().multiply(signo.nuevosNetos()));
                        declarada=declarada.add(g.monto().multiply(signo.inicial()));
                    } catch (MovimientoException ex) {
                        // No asignar signo a una corrección de origen desconocido o incompatible.
                        inconsistentes+=g.cantidad();
                    }
                }
            }
        }
        long paginas=total/tamano+(total%tamano==0?0:1);
        if (exportacion && total > MAX_EXPORTACION) {
            throw MovimientoException.invalido("La exportación admite hasta 500 registros. Reduce el período o aplica filtros.");
        }
        java.util.List<com.smartahorro.smart_ahorro_api.dto.RegistroHistorialResponse> registros;
        if (exportacion) {
            // Misma instantánea REPEATABLE_READ, mismo corte y orden estable en todos los lotes.
            registros = new java.util.ArrayList<>();
            for (long desde = 0; desde < total; desde += 50) {
                registros.addAll(historial.listar(usuario, inicio, corte, filtros, 50, desde));
            }
            if (registros.size() != total) throw new IllegalStateException("Exportación inconsistente.");
        } else {
            registros=offset>=total ? java.util.List.of() : historial.listar(usuario,inicio,corte,filtros,tamano,offset);
        }
        var totales=new HistorialResponse.Totales(ingresos,gastos,ingresos.subtract(gastos),ci,cg,ca,
                nuevos,devoluciones,inconsistentes==0?neto.setScale(2):null,
                inconsistentes==0?declarada.setScale(2):null,inconsistentes,original,ajustes,caj,cp,sinHora);
        return new HistorialResponse(usuario,"COP","America/Bogota",inicio,fin,corte,fin.equals(hoy),
                filtros,pagina,tamano,total,paginas,totales,registros,historial.opciones(usuario));
    }
}
