package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.FiltroHistorial;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Set;
import java.util.List;
import java.util.HashSet;
import java.util.Arrays;
import java.math.BigDecimal;
import org.springframework.util.MultiValueMap;

/** Valida parámetros HTTP antes de invocar los servicios de consulta. */
final class ParametrosConsultaFinanciera {
    private final MultiValueMap<String, String> parametros;

    ParametrosConsultaFinanciera(MultiValueMap<String, String> parametros, Set<String> permitidos) {
        this.parametros = parametros;
        for (var entrada : parametros.entrySet()) {
            if (!permitidos.contains(entrada.getKey())) {
                throw MovimientoException.invalido("La consulta contiene un parámetro no permitido.");
            }
            if (entrada.getValue().size() != 1 || entrada.getValue().getFirst().isBlank()) {
                throw MovimientoException.invalido("Cada parámetro debe indicarse una sola vez y no puede estar vacío.");
            }
        }
    }

    static Set<String> permitidos(boolean paginacion) {
        var claves = new HashSet<>(Set.of("inicio","fin","tipo","categoriaId","sinClasificar","tipos","categorias","incluirSinClasificar","tiposGasto","origen","metas","montoMin","montoMax","buscar","orden","estadosMeta","estadosPlan"));
        if(paginacion) claves.addAll(Set.of("pagina","tamano"));
        return claves;
    }
    private List<String> lista(String nombre) {
        String v=valor(nombre);
        if(v==null) return List.of();
        if(v.length()>1000) throw MovimientoException.invalido("Lista demasiado extensa.");
        return Arrays.asList(v.split(",",-1));
    }
    private List<Long> ids(String nombre) {
        return lista(nombre).stream().map(v->{
            try { if(!v.matches("[1-9][0-9]{0,18}")) throw new NumberFormatException(); return Long.valueOf(v); }
            catch(NumberFormatException ex) { throw MovimientoException.invalido("Identificador inválido."); }
        }).toList();
    }
    private BigDecimal monto(String nombre) {
        String v=valor(nombre);
        if(v==null) return null;
        if(!v.matches("[0-9]{1,10}(\\.[0-9]{1,2})?")) throw MovimientoException.invalido("Monto inválido.");
        return new BigDecimal(v);
    }
    private boolean booleano(String nombre) {
        String v=valor(nombre);
        if(v!=null && !Set.of("true","false").contains(v)) throw MovimientoException.invalido("Filtro booleano inválido.");
        return "true".equals(v);
    }
    private String valor(String nombre) { return parametros.getFirst(nombre); }

    record Periodo(LocalDate inicio, LocalDate fin) {}

    Periodo periodo() {
        LocalDate inicio = fecha("inicio"), fin = fecha("fin");
        if ((inicio == null) != (fin == null)) {
            throw MovimientoException.invalido("Indica ambas fechas o ninguna para el período predeterminado.");
        }
        return new Periodo(inicio, fin);
    }

    private LocalDate fecha(String nombre) {
        String texto = valor(nombre);
        if (texto == null) return null;
        if (!texto.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw MovimientoException.invalido("Las fechas deben usar el formato AAAA-MM-DD.");
        }
        try { return LocalDate.parse(texto); }
        catch (DateTimeParseException ex) { throw MovimientoException.invalido("La fecha indicada no es válida."); }
    }

    private Long enteroPositivo(String nombre) {
        String texto = valor(nombre);
        if (texto == null) return null;
        if (!texto.matches("[1-9][0-9]{0,18}")) {
            throw MovimientoException.invalido("Se requiere un entero positivo en " + nombre + ".");
        }
        try { return Long.valueOf(texto); }
        catch (NumberFormatException ex) { throw MovimientoException.invalido("Valor numérico fuera del rango admitido."); }
    }

    int entero(String nombre, int predeterminado, int maximo) {
        Long numero = enteroPositivo(nombre);
        if (numero == null) return predeterminado;
        if (numero > maximo) throw MovimientoException.invalido("Valor fuera del rango admitido en " + nombre + ".");
        return numero.intValue();
    }

    FiltroHistorial filtro() {
        FiltroHistorial.Tipo tipo = null;
        String texto = valor("tipo");
        if (texto != null) {
            try { tipo = FiltroHistorial.Tipo.valueOf(texto.toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ex) { throw MovimientoException.invalido("Tipo de registro inválido."); }
        }
        Long categoria = enteroPositivo("categoriaId");
        if (categoria != null && categoria > 4294967295L) {
            throw MovimientoException.invalido("Identificador de categoría fuera del rango admitido.");
        }
        String sin = valor("sinClasificar");
        if (sin != null && !"true".equals(sin) && !"false".equals(sin)) {
            throw MovimientoException.invalido("sinClasificar debe ser true o false.");
        }
        List<FiltroHistorial.Tipo> tipos;
        try { tipos=lista("tipos").stream().map(FiltroHistorial.Tipo::valueOf).toList(); }
        catch(IllegalArgumentException ex) { throw MovimientoException.invalido("Tipo de registro inválido."); }
        return new FiltroHistorial(tipo, categoria, "true".equals(sin), tipos, ids("categorias"), booleano("incluirSinClasificar"),
                lista("tiposGasto"), valor("origen"), ids("metas"), monto("montoMin"), monto("montoMax"), valor("buscar"),
                valor("orden")==null?"recientes":valor("orden"), lista("estadosMeta"), lista("estadosPlan"));
    }
}
