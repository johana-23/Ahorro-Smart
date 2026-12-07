package com.smartahorro.smart_ahorro_api.dto;

import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.util.Locale;

/** Tipo nulo: todos. Categoría nula y sinClasificar falso: sin filtro de categoría. */
public record FiltroHistorial(Tipo tipo, Long categoriaId, boolean sinClasificar) {
    public enum Tipo {
        INGRESO, GASTO, NORMAL, DEVOLUCION, REVERSION_APORTE, COMPENSACION_DEVOLUCION,
        SALDO_INICIAL, AJUSTE_INICIAL_AUMENTO, AJUSTE_INICIAL_DISMINUCION,
        VERSION_PLAN, SALDO_INICIAL_DISPONIBLE, AJUSTE_SALDO_INICIAL;
        public String valorSql() { return name().toLowerCase(Locale.ROOT); }
    }
    public FiltroHistorial {
        if ((categoriaId != null && categoriaId <= 0) || (categoriaId != null && sinClasificar)
                || ((categoriaId != null || sinClasificar) && tipo != null && tipo != Tipo.GASTO)) {
            throw MovimientoException.invalido("El filtro de categoría solo se aplica a gastos; selecciona una categoría o Sin clasificar.");
        }
    }
    public static FiltroHistorial todos() { return new FiltroHistorial(null, null, false); }
}
