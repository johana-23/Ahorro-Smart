package com.smartahorro.smart_ahorro_api.service;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.DashboardFinanzasRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class MovimientoFinancieroService {
    private final UserRepository usuarios;
    private final DashboardFinanzasRepository finanzas;
    private final SaldoDisponibleService disponibles;
    public MovimientoFinancieroService(UserRepository usuarios, DashboardFinanzasRepository finanzas, SaldoDisponibleService disponibles) {
        this.usuarios=usuarios; this.finanzas=finanzas; this.disponibles=disponibles;
    }
    public static LocalDateTime ahora() { return LocalDateTime.now(ZoneId.of("America/Bogota")).truncatedTo(ChronoUnit.MICROS); }
    public void bloquear(long usuario) {
        usuarios.findByIdForUpdate(usuario).orElseThrow(() -> new MovimientoException(HttpStatus.UNAUTHORIZED,"UNAUTHORIZED","Sesión inválida."));
    }
    public static PageRequest pagina(int page,int size) {
        if (page < 0 || size < 1 || size > 50 || (long)page*size > Integer.MAX_VALUE)
            throw MovimientoException.invalido("Paginación inválida.");
        return PageRequest.of(page,size);
    }
    public static BigDecimal monto(String s) {
        if (s == null || !s.matches("[0-9]{1,10}(\\.[0-9]{1,2})?")) throw MovimientoException.invalido("Monto inválido: máximo 10 enteros y 2 decimales.");
        BigDecimal n=new BigDecimal(s).setScale(2);
        if(n.signum()<=0) throw MovimientoException.invalido("El monto debe ser mayor a cero.");
        return n;
    }
    public static String texto(String s, int max) {
        if(s==null || s.strip().isEmpty() || s.strip().length()>max) throw MovimientoException.invalido("Completa los campos de texto obligatorios.");
        return s.strip();
    }
    public static void validarMomento(LocalDate fecha, LocalTime hora, LocalDateTime ahora) {
        if(fecha==null || hora==null || fecha.getYear()<1000 || hora.getNano()%1000!=0 || fecha.atTime(hora).isAfter(ahora))
            throw MovimientoException.invalido("La fecha y hora deben ser reales, no futuras, con máximo seis decimales de segundo.");
    }
    public record Estado(DashboardFinanzasRepository.SaldoInicial inicial, BigDecimal saldo, LocalDateTime ahora) {}
    public record Movimiento(BigDecimal monto, LocalDate fecha, LocalTime hora, boolean gasto) {}
    public Estado estado(long usuario, LocalDateTime ahora) {
        return new Estado(finanzas.saldoInicial(usuario).orElse(null), disponibles.calcular(usuario,ahora).monto(),ahora);
    }
    /** Efecto conocido, o null si el movimiento del día exacto del corte carece de hora. */
    public static BigDecimal efecto(Estado e, Movimiento m) {
        if(m==null || e.inicial()==null) return BigDecimal.ZERO;
        var i=e.inicial();
        if(i.fecha().isAfter(e.ahora().toLocalDate()) || (i.fechaHora()!=null &&
                (!i.fechaHora().toLocalDate().equals(i.fecha()) || i.fechaHora().isAfter(e.ahora())))) return null;
        if(m.fecha().isAfter(e.ahora().toLocalDate()) || (m.hora()!=null && m.fecha().atTime(m.hora()).isAfter(e.ahora()))) return BigDecimal.ZERO;
        if(m.fecha().isBefore(i.fecha()) || (i.fechaHora()==null && !m.fecha().isAfter(i.fecha()))) return BigDecimal.ZERO;
        if(i.fechaHora()!=null && m.fecha().equals(i.fecha())) {
            if(m.hora()==null) return null;
            if(!m.fecha().atTime(m.hora()).isAfter(i.fechaHora())) return BigDecimal.ZERO;
        }
        return m.gasto()?m.monto().negate():m.monto();
    }
    public void validarNuevoGasto(Estado e, Movimiento nuevo) {
        if(e.inicial()==null) throw MovimientoException.conflicto("SALDO_NO_CONFIGURADO","Configura el saldo inicial antes de registrar gastos.");
        BigDecimal efecto=efecto(e,nuevo);
        if(efecto!=null && efecto.signum()==0) return; // Histórico inequívoco.
        if(efecto==null || e.saldo()==null) throw noCalculable();
        if(e.saldo().add(efecto).signum()<0) throw insuficiente();
    }
    public void validarCambio(Estado e, Movimiento anterior, Movimiento nuevo) {
        if(e.inicial()==null) {
            if(nuevo!=null && nuevo.gasto()) throw MovimientoException.conflicto("SALDO_NO_CONFIGURADO","Configura el saldo inicial antes de modificar gastos.");
            return;
        }
        BigDecimal previo=efecto(e,anterior), siguiente=efecto(e,nuevo);
        if(previo==null || siguiente==null) throw noCalculable();
        BigDecimal delta=siguiente.subtract(previo);
        if(e.saldo()==null) { if(delta.signum()<0) throw noCalculable(); return; }
        if(e.saldo().add(delta).compareTo(e.saldo().min(BigDecimal.ZERO))<0) throw insuficiente();
    }
    public void verificarResultado(long usuario, Estado e, Movimiento anterior, Movimiento nuevo, boolean aclaracion) {
        BigDecimal posterior=disponibles.calcular(usuario,e.ahora()).monto();
        if(aclaracion || e.saldo()==null) return;
        if(posterior==null) throw noCalculable();
        var previo=efecto(e,anterior); var siguiente=efecto(e,nuevo);
        if(previo==null || siguiente==null) throw noCalculable();
        if(posterior.compareTo(e.saldo().add(siguiente.subtract(previo)))!=0)
            throw new IllegalStateException("El saldo persistido no coincide con la transición validada");
        if(posterior.compareTo(e.saldo().min(BigDecimal.ZERO))<0) throw insuficiente();
    }
    private static MovimientoException noCalculable() { return MovimientoException.conflicto("SALDO_NO_CALCULABLE","Aclara los movimientos históricos antes de realizar esta operación."); }
    private static MovimientoException insuficiente() { return MovimientoException.conflicto("SALDO_INSUFICIENTE","La operación supera el saldo disponible o agrava un saldo negativo."); }
}
