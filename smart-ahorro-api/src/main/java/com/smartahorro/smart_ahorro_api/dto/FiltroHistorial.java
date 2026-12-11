package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.util.Locale;
import java.util.List;
import java.math.BigDecimal;

/** Tipo nulo: todos. Categoría nula y sinClasificar falso: sin filtro de categoría. */
public record FiltroHistorial(Tipo tipo, Long categoriaId, boolean sinClasificar,
        List<Tipo> tipos, List<Long> categorias, boolean incluirSinClasificar,
        List<String> tiposGasto, String origen, List<Long> metas, BigDecimal montoMin,
        BigDecimal montoMax, String buscar, String orden, List<String> estadosMeta, List<String> estadosPlan) {
    public FiltroHistorial(Tipo tipo, Long categoriaId, boolean sinClasificar) {
        this(tipo,categoriaId,sinClasificar,List.of(),List.of(),false,List.of(),null,List.of(),null,null,null,"recientes",List.of(),List.of());
    }
    private static <T> List<T> lista(List<T> valores) {
        if (valores == null || valores.size()>50 || valores.stream().anyMatch(java.util.Objects::isNull)
                || valores.stream().distinct().count()!=valores.size()) throw MovimientoException.invalido("Lista de filtros inválida.");
        return List.copyOf(valores);
    }
    private static boolean montoValido(BigDecimal v) {
        return v == null || (v.signum()>=0 && v.scale()<=2 && v.compareTo(new BigDecimal("9999999999.99"))<=0);
    }
    public boolean avanzado() { return !tipos.isEmpty() || !categorias.isEmpty() || incluirSinClasificar || !tiposGasto.isEmpty()
            || origen!=null || !metas.isEmpty() || montoMin!=null || montoMax!=null || buscar!=null || !"recientes".equals(orden)
            || !estadosMeta.isEmpty() || !estadosPlan.isEmpty(); }
    public boolean sinFiltros() { return tipo==null && categoriaId==null && !sinClasificar && !avanzado(); }

    public enum Tipo {
        INGRESO, GASTO, NORMAL, DEVOLUCION, REVERSION_APORTE, COMPENSACION_DEVOLUCION,
        SALDO_INICIAL, AJUSTE_INICIAL_AUMENTO, AJUSTE_INICIAL_DISMINUCION,
        VERSION_PLAN, SALDO_INICIAL_DISPONIBLE, AJUSTE_SALDO_INICIAL;
        public String valorSql() { return name().toLowerCase(Locale.ROOT); }
    }
    public FiltroHistorial {
        tipos=lista(tipos); categorias=lista(categorias); tiposGasto=lista(tiposGasto); metas=lista(metas);
        estadosMeta=lista(estadosMeta); estadosPlan=lista(estadosPlan);
        if ((tipo!=null && !tipos.isEmpty()) || ((categoriaId!=null || sinClasificar) && (!categorias.isEmpty() || incluirSinClasificar))
                || categorias.stream().anyMatch(v->v<=0 || v>4294967295L) || metas.stream().anyMatch(v->v<=0)
                || !List.of("fijo","variable").containsAll(tiposGasto)
                || !List.of("en_progreso","cumplida","cancelada").containsAll(estadosMeta)
                || !List.of("activo","pausado","finalizado","cumplido").containsAll(estadosPlan)
                || orden==null || !List.of("recientes","antiguos","monto_mayor","monto_menor").contains(orden)
                || !montoValido(montoMin) || !montoValido(montoMax) || (montoMin!=null && montoMax!=null && montoMin.compareTo(montoMax)>0)
                || (origen!=null && (origen.isBlank() || origen.length()>100)) || (buscar!=null && (buscar.isBlank() || buscar.length()>200))) {
            throw MovimientoException.invalido("Filtros avanzados inválidos.");
        }

        if ((categoriaId != null && categoriaId <= 0) || (categoriaId != null && sinClasificar)
                || ((categoriaId != null || sinClasificar) && tipo != null && tipo != Tipo.GASTO)) {
            throw MovimientoException.invalido("El filtro de categoría solo se aplica a gastos; selecciona una categoría o Sin clasificar.");
        }
    }
    public static FiltroHistorial todos() { return new FiltroHistorial(null, null, false); }
}
