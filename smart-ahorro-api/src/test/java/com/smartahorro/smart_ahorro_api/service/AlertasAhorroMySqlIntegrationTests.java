package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AlertasAhorroMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired MetaAhorroService metas;
    @Autowired AporteMetaService aportes;
    @Autowired NotificacionService avisos;
    @Autowired AlertasAhorroService alertas;

    @BeforeEach void proteger() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }
    private String clave() { return UUID.randomUUID().toString(); }
    private long usuario() {
        long u = registro.register(new RegisterRequest("Usuario alertas", "alertas-" + clave() + "@example.invalid", "ClavePrueba123"));
        var corte = MovimientoFinancieroService.ahora().minusDays(1);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",
                u, new BigDecimal("2000.00"), corte.toLocalDate(), corte);
        return u;
    }
    private long meta(long u, String objetivo, String inicial) {
        return metas.registrar(u, new MetaAhorroRequest("Viaje", objetivo, 6, inicial, clave())).movimientoId();
    }
    private long cantidad(long u, String tipo) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notificacion WHERE usuario_idusuario=? AND tipo_notificacion=?", Long.class, u, tipo);
    }
    private long plan(long m) {
        jdbc.update("INSERT INTO plan_ahorro(meta_ahorro_idmeta_ahorro,monto_aporte,frecuencia,fecha_inicio,estado_plan) VALUES (?,?,'mensual',?,'activo')",
                m, new BigDecimal("100"), MovimientoFinancieroService.ahora().toLocalDate().minusMonths(1));
        return jdbc.queryForObject("SELECT idplan FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro=? AND estado_plan='activo'", Long.class, m);
    }
    private long cuota(long p, LocalDate fecha) {
        jdbc.update("INSERT INTO aporte_programado(plan_ahorro_idplan,fecha_programada,monto_esperado,estado) VALUES (?,?,100,'pendiente')", p, fecha);
        return jdbc.queryForObject("SELECT idaporte_programado FROM aporte_programado WHERE plan_ahorro_idplan=? AND fecha_programada=?", Long.class, p, fecha);
    }
    @Test void umbralExactoYReintento() {
        long u=usuario(), m=meta(u,"1000","249.99");
        assertEquals(0L,cantidad(u,"progreso")); // El porcentaje visual redondea a 25.00.
        var req=new RegistrarAporteRequest("0.01",null,clave(),null);
        aportes.registrar(u,m,req);
        assertEquals(1L,cantidad(u,"progreso"));
        var n=avisos.listar(u,null,0,15).contenido().getFirst();
        avisos.marcarLeida(u,n.id());
        assertTrue(aportes.registrar(u,m,req).solicitudRepetida());
        assertEquals(0L,avisos.contarNoLeidas(u));
        assertEquals(1L,cantidad(u,"progreso"));
    }
    @Test void variosHitosCumplimientoYReaperturaSinDuplicar() {
        long u=usuario(), m=meta(u,"100","0");
        var a=aportes.registrar(u,m,new RegistrarAporteRequest("100",null,clave(),null));
        assertEquals(3L,cantidad(u,"progreso"));
        assertEquals(1L,cantidad(u,"meta_alcanzada"));
        aportes.revertir(u,a.movimientoId(),new CorregirAporteRequest("50","Corrección",clave()));
        aportes.registrar(u,m,new RegistrarAporteRequest("50",null,clave(),null));
        assertEquals(3L,cantidad(u,"progreso"));
        assertEquals(1L,cantidad(u,"meta_alcanzada"));
    }
    @Test void creacionEdicionYAjusteInicial() {
        long u=usuario(), m=meta(u,"1000","300");
        assertEquals(1L,cantidad(u,"progreso"));
        metas.actualizar(u,m,new MetaAhorroRequest("Viaje","600",6,null,null));
        assertEquals(2L,cantidad(u,"progreso"));
        aportes.ajustarAhorroInicial(u,m,new AjustarAhorroInicialRequest("aumento","300","Corrección inicial",clave()));
        assertEquals(3L,cantidad(u,"progreso"));
        assertEquals(1L,cantidad(u,"meta_alcanzada"));
    }
    @Test void vencidasParcialesSinDuplicarNiAlertarCuotasPagadasOInactivas() {
        long u=usuario(), m=meta(u,"1000","0"), p=plan(m);
        var hoy=MovimientoFinancieroService.ahora().toLocalDate();
        long q=cuota(p,hoy.minusDays(3)), pagada=cuota(p,hoy.minusDays(2));
        cuota(p,hoy); cuota(p,hoy.plusDays(1));
        aportes.registrar(u,m,new RegistrarAporteRequest("40",null,clave(),q));
        aportes.registrar(u,m,new RegistrarAporteRequest("100",null,clave(),pagada));
        long historico=plan(meta(u,"1000","0")); cuota(historico,hoy.minusDays(1));
        jdbc.update("UPDATE plan_ahorro SET estado_plan='pausado' WHERE idplan=?",historico);
        long otro=usuario(); cuota(plan(meta(otro,"1000","0")),hoy.minusDays(1));
        alertas.evaluarIncumplimientos(u);
        assertEquals(1L,cantidad(u,"alerta")); assertEquals(0L,cantidad(otro,"alerta"));
        var n=avisos.listar(u,null,0,15).contenido().getFirst();
        assertTrue(n.mensaje().contains("Esperado: COP 100.00"));
        assertTrue(n.mensaje().contains("registrado: COP 40.00"));
        assertTrue(n.mensaje().contains("pendiente: COP 60.00"));
        avisos.marcarLeida(u,n.id());
        alertas.evaluarIncumplimientos(u);
        assertEquals(1L,cantidad(u,"alerta")); assertEquals(0L,avisos.contarNoLeidas(u));
    }
}
