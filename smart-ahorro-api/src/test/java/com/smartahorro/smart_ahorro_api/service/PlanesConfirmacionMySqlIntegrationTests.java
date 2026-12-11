package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.ConfirmarPlanRequest;
import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.PerfilRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.PlanAhorroRepository;
import com.smartahorro.smart_ahorro_api.service.CalendarioAhorroService.Frecuencia;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PlanesConfirmacionMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired MetaAhorroService metas;
    @Autowired PerfilService perfiles;
    @Autowired PlanAhorroService servicio;
    @Autowired PlanAhorroRepository planes;

    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private String clave() { return UUID.randomUUID().toString(); }
    private long usuario() {
        long id = registro.register(new RegisterRequest("Usuario Planes", "plan-" + clave() + "@example.invalid", "ClavePrueba123"));
        perfiles.actualizar(id, new PerfilRequest("Usuario Planes", new BigDecimal("1000.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO));
        return id;
    }
    private long meta(long usuario) {
        return metas.registrar(usuario, new MetaAhorroRequest("Viaje", "300.00", 3, "0", clave())).movimientoId();
    }
    private ConfirmarPlanRequest solicitud(String monto, Long anterior, String destino, boolean acepta) {
        return new ConfirmarPlanRequest(Frecuencia.mensual, monto, anterior, destino, acepta, clave());
    }
    @Test void confirmaUnaSolaVezSinMoverDinero() {
        long u = usuario(), m = meta(u);
        var req = solicitud("100.00", null, null, false);
        var r = servicio.confirmar(u, m, req);
        assertEquals("plan", r.tipo());
        assertFalse(r.solicitudRepetida());
        var repetida = servicio.confirmar(u, m, req);
        assertTrue(repetida.solicitudRepetida());
        assertEquals(r.movimientoId(), repetida.movimientoId());
        assertEquals(1, planes.listarPorMeta(u, m).size());
        assertEquals(3, planes.cuotas(u, r.movimientoId()).size());
        assertEquals("0.00", metas.consultar(u, m).montoActual());
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?", Long.class, m));
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM solicitud_movimiento WHERE usuario_idusuario=? AND tipo_movimiento='plan'", Long.class, u));
        var distinto = new ConfirmarPlanRequest(Frecuencia.mensual, "101.00", null, null, false, req.claveIdempotencia());
        assertEquals("IDEMPOTENCIA_CONFLICTO", assertThrows(MovimientoException.class, () -> servicio.confirmar(u, m, distinto)).codigo());
    }
    @Test void sustituyeYConservaCuotasYRechazaVersionDesactualizada() {
        long u = usuario(), m = meta(u);
        long a = servicio.confirmar(u, m, solicitud("100", null, null, false)).movimientoId();
        var cuotas = planes.cuotas(u, a);
        var req = solicitud("150", a, "pausado", false);
        long b = servicio.confirmar(u, m, req).movimientoId();
        assertNotEquals(a, b);
        assertEquals("pausado", planes.buscar(u, a).orElseThrow().estado());
        assertEquals("activo", planes.buscar(u, b).orElseThrow().estado());
        assertEquals(cuotas, planes.cuotas(u, a));
        assertEquals(2, planes.listarPorMeta(u, m).size());
        assertEquals(b, servicio.confirmar(u, m, req).movimientoId());
        assertEquals("PLAN_ACTIVO_CAMBIO", assertThrows(MovimientoException.class,
                () -> servicio.confirmar(u, m, solicitud("120", a, "finalizado", false))).codigo());
    }
    @Test void exigeAceptarAdvertenciasYProtegePropiedad() {
        long u = usuario(), ajeno = usuario(), m = meta(u);
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, assertThrows(MovimientoException.class,
                () -> servicio.confirmar(ajeno, m, solicitud("100", null, null, false))).status());
        assertEquals("PLAN_REQUIERE_CONFIRMACION", assertThrows(MovimientoException.class,
                () -> servicio.confirmar(u, m, solicitud("10", null, null, false))).codigo());
        assertTrue(planes.listarPorMeta(u, m).isEmpty());
        perfiles.actualizar(u, new PerfilRequest("Usuario Planes", BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO));
        assertEquals("PLAN_REQUIERE_CONFIRMACION", assertThrows(MovimientoException.class,
                () -> servicio.confirmar(u, m, solicitud("100", null, null, false))).codigo());
        var r = servicio.confirmar(u, m, solicitud("100", null, null, true));
        assertEquals(0, planes.buscar(u, r.movimientoId()).orElseThrow().montoSugerido().signum());
    }
    @Test void revierteReemplazoSiFallaPersistenciaDespuesDeCambiarEstado() {
        long u = usuario(), m = meta(u);
        long a = servicio.confirmar(u, m, solicitud("100", null, null, false)).movimientoId();
        var cuotas = planes.cuotas(u, a);
        // Capacidad negativa válida en el perfil, pero fuera de DECIMAL(12,2) del plan.
        perfiles.actualizar(u, new PerfilRequest("Usuario Planes", BigDecimal.ZERO,
                new BigDecimal("9999999999.99"), new BigDecimal("9999999999.99")));
        var req = solicitud("100", a, "finalizado", true);
        assertThrows(MovimientoException.class, () -> servicio.confirmar(u, m, req));
        assertEquals("activo", planes.buscar(u, a).orElseThrow().estado());
        assertEquals(cuotas, planes.cuotas(u, a));
        assertEquals(1, planes.listarPorMeta(u, m).size());
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM solicitud_movimiento WHERE usuario_idusuario=? AND clave_idempotencia=?", Long.class, u, req.claveIdempotencia()));
    }
}
