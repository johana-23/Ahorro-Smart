package com.smartahorro.smart_ahorro_api.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.server.ResponseStatusException;

import com.smartahorro.smart_ahorro_api.dto.AjusteSaldoInicialRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.dto.SaldoInicialRequest;
import com.smartahorro.smart_ahorro_api.repository.SaldoInicialRepository;

/** Transacciones independientes. Los usuarios sintéticos se conservan solo en la BD de pruebas. */
@SpringBootTest
class SaldoInicialTransaccionesTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired SaldoInicialService saldos;
    @MockitoSpyBean SaldoInicialRepository repositorio;

    @BeforeEach void verificarBase() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class),
                "No ejecutar pruebas fuera de la base aislada");
    }

    private long cuenta() {
        return registro.register(new RegisterRequest("Usuario prueba transacciones",
                "saldo-tx-" + UUID.randomUUID() + "@example.invalid", "ClavePrueba123"));
    }

    private int cantidad(long usuarioId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM saldo_inicial_usuario WHERE usuario_idusuario=?", Integer.class, usuarioId);
    }

    private <T> List<T> simultaneas(Callable<T> operacion) throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var listos = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        Callable<T> tarea = () -> {
            listos.countDown();
            if (!inicio.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Inicio concurrente agotado");
            return operacion.call();
        };
        try {
            var a = executor.submit(tarea);
            var b = executor.submit(tarea);
            assertTrue(listos.await(10, TimeUnit.SECONDS));
            inicio.countDown();
            return List.of(a.get(40, TimeUnit.SECONDS), b.get(40, TimeUnit.SECONDS));
        } finally {
            inicio.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(45, TimeUnit.SECONDS), "Las tareas deben finalizar");
        }
    }

    @Test void registroConcurrenteYReintentoConcurrenteNoDuplican() throws Exception {
        long id = cuenta();
        var registros = simultaneas(() -> {
            try {
                saldos.registrar(id, new SaldoInicialRequest(new BigDecimal("100.00")));
                return 201;
            } catch (ResponseStatusException e) {
                return e.getStatusCode().value();
            }
        });
        assertEquals(List.of(201, 409), registros.stream().sorted().toList());
        assertEquals(1, cantidad(id));
        var datos = new AjusteSaldoInicialRequest(new BigDecimal("200.25"), "Reintento concurrente", UUID.randomUUID().toString());
        var recibos = simultaneas(() -> saldos.ajustar(id, datos));
        assertEquals(recibos.get(0), recibos.get(1));
        assertEquals(1, saldos.historial(id).ajustes().size());
        assertEquals(0, new BigDecimal("200.25").compareTo(saldos.consultar(id).montoInicialVigente()));
    }

    @Test void falloDeAuditoriaRevierteLaActualizacionDelSaldo() {
        long id = cuenta();
        var original = saldos.registrar(id, new SaldoInicialRequest(new BigDecimal("500.00")));
        long saldoId = repositorio.buscar(id).orElseThrow().id();
        doThrow(new IllegalStateException("Fallo simulado de auditoría"))
                .when(repositorio).registrarAjuste(eq(saldoId), eq(id), any(BigDecimal.class), any(BigDecimal.class),
                        anyString(), any(LocalDateTime.class), anyString());
        var datos = new AjusteSaldoInicialRequest(new BigDecimal("750.00"), "Corrección", UUID.randomUUID().toString());
        // Spring traduce IllegalStateException lanzada desde un @Repository.
        var excepcion = assertThrows(InvalidDataAccessApiUsageException.class,
                () -> saldos.ajustar(id, datos));
        var causa = assertInstanceOf(IllegalStateException.class, excepcion.getMostSpecificCause());
        assertEquals("Fallo simulado de auditoría", causa.getMessage());
        // Consultas posteriores, fuera de la transacción fallida: deben observar el estado anterior.
        var actual = saldos.consultar(id);
        assertEquals(0, original.montoInicialVigente().compareTo(actual.montoInicialVigente()));
        assertEquals(original.fechaReferencia(), actual.fechaReferencia());
        assertNotNull(original.fechaHoraReferencia());
        assertEquals(original.fechaHoraReferencia(), actual.fechaHoraReferencia());
        assertTrue(saldos.historial(id).ajustes().isEmpty());
    }
}
