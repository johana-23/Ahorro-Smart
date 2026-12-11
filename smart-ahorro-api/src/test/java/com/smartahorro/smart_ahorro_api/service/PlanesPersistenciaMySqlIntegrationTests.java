package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Calendario;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

/** Persistencia real, exclusivamente en el esquema de pruebas. */
@SpringBootTest
class PlanesPersistenciaMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired MetaAhorroService metas;
    @Autowired PlanAhorroRepository planes;
    @Autowired CalendarioAhorroService calendarios;
    @Autowired MovimientoFinancieroService finanzas;
    @Autowired PlatformTransactionManager transacciones;
    private TransactionTemplate tx;

    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        tx = new TransactionTemplate(transacciones);
        tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    private long usuario() {
        return registro.register(new RegisterRequest("Usuario Planes",
                "plan-" + UUID.randomUUID() + "@example.invalid", "ClavePrueba123"));
    }
    private long meta(long usuario) {
        return metas.registrar(usuario, new MetaAhorroRequest("Viaje", "100.00", 3,
                "0", UUID.randomUUID().toString())).movimientoId();
    }
    private Calendario calendario() {
        LocalDate inicio = MovimientoFinancieroService.ahora().toLocalDate();
        return calendarios.calcular(new BigDecimal("100.00"), inicio, inicio.plusMonths(3),
                Frecuencia.mensual, null);
    }
    private long guardar(long usuario, long meta, Calendario calendario) {
        return tx.execute(status -> {
            finanzas.bloquear(usuario);
            return planes.crearConCuotas(usuario, meta, calendario.aporteRequerido(),
                    Frecuencia.mensual, new BigDecimal("100.00"), calendario);
        });
    }
    @Test void guardaPlanCuotasExactasYNoRegistraAportesReales() {
        long usuario = usuario(), meta = meta(usuario);
        var calendario = calendario();
        long id = guardar(usuario, meta, calendario);
        var plan = planes.buscar(usuario, id).orElseThrow();
        assertEquals("activo", plan.estado());
        assertEquals(calendario.limite(), plan.fechaFin());
        assertEquals(calendario.aporteRequerido(), plan.montoAporte());
        assertEquals(List.of(plan), planes.listarPorMeta(usuario, meta));
        var cuotas = planes.cuotas(usuario, id);
        assertEquals(3, cuotas.size());
        assertEquals(new BigDecimal("33.34"), cuotas.getFirst().montoEsperado());
        assertEquals(new BigDecimal("33.32"), cuotas.getLast().montoEsperado());
        assertEquals(new BigDecimal("100.00"), cuotas.stream().map(PlanAhorroRepository.CuotaPersistida::montoEsperado)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertTrue(cuotas.stream().allMatch(c -> "pendiente".equals(c.estado())));
        assertEquals("0.00", metas.consultar(usuario, meta).montoActual());
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?", Long.class, meta));
    }
    @Test void protegePropiedadYSegundoPlanActivo() {
        long usuario = usuario(), ajeno = usuario(), meta = meta(usuario);
        long id = guardar(usuario, meta, calendario());
        assertTrue(planes.buscar(ajeno, id).isEmpty());
        assertTrue(planes.listarPorMeta(ajeno, meta).isEmpty());
        assertTrue(planes.cuotas(ajeno, id).isEmpty());
        assertThrows(MovimientoException.class, () -> guardar(ajeno, meta, calendario()));
        assertThrows(MovimientoException.class, () -> guardar(usuario, meta, calendario()));
        assertEquals(1, planes.listarPorMeta(usuario, meta).size());
    }
    @Test void falloDeCalendarioReviertePlanCompleto() {
        long usuario = usuario(), meta = meta(usuario);
        var c = calendario();
        var repetida = c.cuotas().getFirst();
        var invalido = new Calendario(c.frecuencia(), c.inicio(), c.limite(), c.periodosDisponibles(),
                c.montoPendiente(), c.aporteRequerido(), c.aporteEvaluado(),
                List.of(repetida, repetida), c.totalProgramado(), c.faltanteAlVencimiento(), c.cubreObjetivo());
        assertThrows(MovimientoException.class, () -> guardar(usuario, meta, invalido));
        assertTrue(planes.listarPorMeta(usuario, meta).isEmpty());
    }
    @Test void requiereTransaccionYAdmiteCapacidadDesconocidaSinInventarCero() {
        long usuario = usuario(), meta = meta(usuario);
        var c = calendario();
        assertThrows(IllegalTransactionStateException.class, () -> planes.crearConCuotas(usuario,
                meta, null, null, null, c));
        long id = tx.execute(status -> {
            finanzas.bloquear(usuario);
            return planes.crearConCuotas(usuario, meta, null, null, null, c);
        });
        var p = planes.buscar(usuario, id).orElseThrow();
        assertNull(p.montoSugerido());
        assertNull(p.frecuenciaSugerida());
        assertNull(p.capacidadEvaluada());
    }
}
