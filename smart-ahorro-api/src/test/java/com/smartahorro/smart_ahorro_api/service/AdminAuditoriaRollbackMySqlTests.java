package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AdminRolCrearRequest;
import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import com.smartahorro.smart_ahorro_api.repository.AuditoriaAccesoRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Prueba de atomicidad en MySQL: fallo inyectado despues de materializar ambas escrituras.
 * No usa contrasenas de cuentas ni emite tokens. Solo simula la vigencia de un JTI
 * en el contexto de pruebas; la revalidacion de rol, permisos y bloqueos es real.
 */
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "spring.sql.init.mode=never",
        "smart-ahorro.recordatorios.programador.habilitado=false"})
class AdminAuditoriaRollbackMySqlTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired AdminRolService roles;
    @MockitoSpyBean TokenRevocationService sesiones;
    @MockitoSpyBean AuditoriaAccesoRepository auditoria;
    @PersistenceContext EntityManager em;

    @Test void falloDeAuditoriaRevierteRolYEventoEnMysql() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class),
                "No ejecutar fuera de la base RBAC de pruebas");
        Long actor = jdbc.queryForObject("""
                SELECT MIN(u.id) FROM users u JOIN usuario_rol ur ON ur.usuario_id=u.id
                JOIN rol r ON r.idrol=ur.rol_id
                WHERE u.activo=1 AND r.codigo='ADMINISTRADOR' AND r.activo=1 AND r.protegido=1
                """, Long.class);
        assertNotNull(actor, "Debe existir el administrador inicial de pruebas");
        String sufijo = UUID.randomUUID().toString().replace("-", "").toUpperCase(java.util.Locale.ROOT);
        String codigo = "ROLLBACK_" + sufijo;
        String motivo = "Prueba rollback " + sufijo;
        String jti = "jti-prueba-rollback-" + sufijo;
        assertEquals(0L, contarRol(codigo));
        assertEquals(0L, contarEvento(motivo));
        doReturn(true).when(sesiones).isActive(jti, actor);
        AtomicBoolean escriturasMaterializadas = new AtomicBoolean(false);
        doAnswer(inv -> {
            AuditoriaAcceso evento = inv.getArgument(0);
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals(actor, evento.getActorId());
            assertEquals("ROL_CREADO", evento.getAccion());
            assertEquals(motivo, evento.getMotivo());
            // Persistencia real en el mismo contexto transaccional del servicio.
            em.persist(evento);
            em.flush();
            assertEquals(1L, contarRol(codigo));
            assertEquals(1L, contarEvento(motivo));
            escriturasMaterializadas.set(true);
            throw new DataIntegrityViolationException("Fallo de auditoria inyectado para prueba");
        }).when(auditoria).save(any(AuditoriaAcceso.class));

        // No hay transaccion externa que enmascare el comportamiento del servicio.
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        var error = assertThrows(DataIntegrityViolationException.class,
                () -> roles.crear(actor, jti, new AdminRolCrearRequest(codigo, "Prueba rollback", null, motivo)));
        assertEquals("Fallo de auditoria inyectado para prueba", error.getMessage());
        assertTrue(escriturasMaterializadas.get(), "El fallo debe ocurrir despues de ambas escrituras");
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertEquals(0L, contarRol(codigo));
        assertEquals(0L, contarEvento(motivo));
        System.out.println("RBAC_ROLLBACK_ROL_Y_AUDITORIA_VERIFICADO");
    }

    private long contarRol(String codigo) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM rol WHERE codigo=?", Long.class, codigo);
    }
    private long contarEvento(String motivo) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_acceso WHERE motivo=?", Long.class, motivo);
    }
}
