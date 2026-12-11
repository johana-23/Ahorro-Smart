package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;

/** Diagnostico opt-in del bootstrap real; nunca confirma la cuenta sintetica. */
@EnabledIfEnvironmentVariable(named = "SMART_AHORRO_DIAGNOSTICO_BOOTSTRAP", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.jpa.hibernate.ddl-auto=none", "spring.sql.init.mode=never",
        "smart-ahorro.recordatorios.programador.habilitado=false",
        "spring.jpa.show-sql=false", "logging.level.org.hibernate=OFF",
        "logging.level.org.springframework.jdbc=OFF"})
class AdministradorInicialMySqlDiagnosticoTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired AdministradorInicialService servicio;
    @Autowired PlatformTransactionManager transactionManager;
    @PersistenceContext EntityManager em;

    @Test
    void diagnosticarCreacionRealSinConfirmar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class),
                "Destino incorrecto: no se ejecutara ninguna escritura");
        long admin = contar("SELECT COUNT(*) FROM usuario_rol ur JOIN rol r ON r.idrol=ur.rol_id WHERE r.codigo='ADMINISTRADOR'");
        long usuarios = contar("SELECT COUNT(*) FROM users");
        long vinculos = contar("SELECT COUNT(*) FROM usuario_rol");
        long eventos = contar("SELECT COUNT(*) FROM auditoria_acceso");
        System.out.printf("ESTADO_PREVIO usuarios=%d asignaciones=%d administradores=%d auditorias=%d%n",
                usuarios, vinculos, admin, eventos);
        assertEquals(0L, admin, "Ya existe una asignacion ADMINISTRADOR; detener y revisar sin recrear");
        assertEquals(0L, usuarios, "La base RBAC ya contiene cuentas; detener y revisar antes del diagnostico");
        String correo = "diagnostico-" + UUID.randomUUID() + "@example.invalid";
        char[] clave = ("Diagnostico!" + UUID.randomUUID()).toCharArray();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        boolean correcto = false;
        try {
            tx.executeWithoutResult(status -> {
                try {
                    long id = servicio.crear("Diagnostico RBAC", correo, clave);
                    em.flush();
                    assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE id=? AND activo=1", Long.class, id).longValue());
                    assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM usuario_rol ur JOIN rol r ON r.idrol=ur.rol_id WHERE ur.usuario_id=? AND r.codigo='ADMINISTRADOR'", Long.class, id).longValue());
                    assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_acceso WHERE objetivo_id=? AND accion='ADMINISTRADOR_INICIAL_CREADO'", Long.class, id).longValue());
                    Long eventoId = jdbc.queryForObject("SELECT idauditoria FROM auditoria_acceso WHERE objetivo_id=? AND accion='ADMINISTRADOR_INICIAL_CREADO'", Long.class, id);
                    em.clear();
                    AuditoriaAcceso evento = em.find(AuditoriaAcceso.class, eventoId);
                    assertNotNull(evento);
                    assertNull(evento.getAntes());
                    assertEquals(Map.of("roles", List.of("ADMINISTRADOR"), "activo", true), evento.getDespues());
                    System.out.println("JSON_AUDITORIA_LECTURA_VERIFICADA");
                    System.out.println("ESCRITURAS_SINTETICAS_VERIFICADAS");
                } finally {
                    status.setRollbackOnly();
                }
            });
            correcto = true;
        } catch (RuntimeException | AssertionError ex) {
            imprimirDiagnostico(ex);
        } finally {
            Arrays.fill(clave, '\0');
        }
        assertEquals(usuarios, contar("SELECT COUNT(*) FROM users"), "Conteo usuarios tras rollback");
        assertEquals(vinculos, contar("SELECT COUNT(*) FROM usuario_rol"), "Conteo asignaciones tras rollback");
        assertEquals(eventos, contar("SELECT COUNT(*) FROM auditoria_acceso"), "Conteo auditorias tras rollback");
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Long.class, correo).longValue());
        System.out.println("ROLLBACK_DIAGNOSTICO_VERIFICADO");
        assertTrue(correcto, "Fallo real de bootstrap; revisar DIAGNOSTICO_CAUSA (sin datos privados)");
        System.out.println("ROL05_T11_DIAGNOSTICO_OK");
    }

    private long contar(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }

    private static void imprimirDiagnostico(Throwable ex) {
        for (int i = 0; ex != null && i < 12; i++, ex = ex.getCause()) {
            System.out.printf("DIAGNOSTICO_CAUSA %d tipo=%s%n", i, ex.getClass().getName());
            if (ex instanceof SQLException sql) {
                System.out.printf("DIAGNOSTICO_SQL estado=%s codigo=%d%n", sql.getSQLState(), sql.getErrorCode());
            }
            if (ex instanceof com.smartahorro.smart_ahorro_api.exception.AdministracionException admin) {
                System.out.printf("DIAGNOSTICO_REGLA codigo=%s%n", admin.codigo());
            }
            Arrays.stream(ex.getStackTrace()).limit(3).forEach(frame ->
                    System.out.printf("DIAGNOSTICO_ORIGEN %s.%s:%d%n", frame.getClassName(), frame.getMethodName(), frame.getLineNumber()));
            Arrays.stream(ex.getStackTrace()).filter(frame -> frame.getClassName().startsWith("com.smartahorro."))
                    .findFirst().ifPresent(frame -> System.out.printf("DIAGNOSTICO_PROYECTO %s.%s:%d%n", frame.getClassName(), frame.getMethodName(), frame.getLineNumber()));
        }
    }
}
