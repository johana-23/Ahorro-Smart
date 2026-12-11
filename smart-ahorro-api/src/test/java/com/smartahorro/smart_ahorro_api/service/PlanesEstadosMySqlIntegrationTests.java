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
class PlanesEstadosMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired MetaAhorroService metas;
    @Autowired PlanAhorroRepository planes;
    @Autowired PlanAhorroService servicio;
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
    @Test void pausaConservaCuotasYEsRepetible() {
        long usuario = usuario(), meta = meta(usuario);
        long id = guardar(usuario, meta, calendario());
        var anterior = planes.buscar(usuario, id).orElseThrow();
        var cuotas = planes.cuotas(usuario, id);
        var pausado = servicio.pausar(usuario, id);
        assertEquals("pausado", pausado.estado());
        assertEquals(anterior.fechaFin(), pausado.fechaFin());
        assertEquals(anterior.montoAporte(), pausado.montoAporte());
        assertEquals(cuotas, planes.cuotas(usuario, id));
        assertEquals(pausado, servicio.pausar(usuario, id));
        assertEquals("0.00", metas.consultar(usuario, meta).montoActual());
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?", Long.class, meta));
    }

    @Test void finalizaConservaHistorialYRechazaPausaPosterior() {
        long usuario = usuario(), meta = meta(usuario);
        long id = guardar(usuario, meta, calendario());
        var cuotas = planes.cuotas(usuario, id);
        var finalizado = servicio.finalizar(usuario, id);
        assertEquals("finalizado", finalizado.estado());
        assertEquals(finalizado, servicio.finalizar(usuario, id));
        assertThrows(MovimientoException.class, () -> servicio.pausar(usuario, id));
        assertEquals(cuotas, planes.cuotas(usuario, id));
        assertEquals(List.of(finalizado), planes.listarPorMeta(usuario, meta));
    }

    @Test void protegePropiedad() {
        long usuario = usuario(), ajeno = usuario(), meta = meta(usuario);
        long id = guardar(usuario, meta, calendario());
        var ex = assertThrows(MovimientoException.class, () -> servicio.pausar(ajeno, id));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.status());
        assertThrows(MovimientoException.class, () -> servicio.finalizar(ajeno, id));
        assertEquals("activo", planes.buscar(usuario, id).orElseThrow().estado());
    }
}
