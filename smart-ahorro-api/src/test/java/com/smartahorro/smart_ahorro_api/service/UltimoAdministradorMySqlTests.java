package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AdminUsuarioEstadoRequest;
import com.smartahorro.smart_ahorro_api.dto.AdminUsuarioRolesRequest;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;

/** Solo para una instalacion aislada y vacia. No usa cuentas ni tokens existentes.
 * Los fixtures de sesion son filas sinteticas; la revalidacion y las mutaciones
 * se ejecutan en los servicios reales, con transacciones independientes en MySQL.
 */
@EnabledIfEnvironmentVariable(named = "SMART_AHORRO_PRUEBA_ULTIMO_ADMIN", matches = "SI")
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "spring.sql.init.mode=never",
        "smart-ahorro.recordatorios.programador.habilitado=false"})
class UltimoAdministradorMySqlTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired AdminUsuarioService usuarios;
    @Autowired AdminRolService roles;
    @Autowired AdminAuditoriaService auditoria;
    @Autowired TokenRevocationService sesiones;

    private record Cuenta(long id, String jti) {}
    private record Resultado(Cuenta actor, Cuenta objetivo, boolean estado, boolean exito, String codigo) {}

    @Test void conservaUnAdministradorEnTresCarreras() throws Exception {
        assertEquals("smart_ahorro_ia_rbac_ultimo_admin_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertEquals(0L, contar("SELECT COUNT(*) FROM users"), "La base debe estar vacia");
        assertEquals(23L, contar("SELECT COUNT(*) FROM permiso"));
        long admin = jdbc.queryForObject("SELECT idrol FROM rol WHERE codigo='ADMINISTRADOR' AND activo=1 AND protegido=1", Long.class);
        Cuenta a = crear("A", admin), b = crear("B", admin);
        for (int ronda = 1; ronda <= 3; ronda++) {
            assertEquals(2L, administradores());
            assertTrue(sesiones.isActive(a.jti(), a.id()));
            assertTrue(sesiones.isActive(b.jti(), b.id()));
            String motivo = "Ultimo administrador ronda " + ronda;
            // 1: estado/estado; 2: roles/roles; 3: estado/roles.
            Resultado ganador = competir(a, b, ronda != 2, ronda == 1, motivo);
            assertEquals(1L, administradores());
            assertEquals(1L, contar("SELECT COUNT(*) FROM auditoria_acceso WHERE motivo=? AND resultado='EXITOSO'", motivo));
            assertEquals(1L, contar("SELECT COUNT(*) FROM auditoria_acceso WHERE motivo=?", motivo));
            assertEquals(ganador.actor().id(), jdbc.queryForObject("""
                    SELECT u.id FROM users u JOIN usuario_rol ur ON u.id=ur.usuario_id
                    JOIN rol r ON r.idrol=ur.rol_id WHERE u.activo=1 AND r.activo=1 AND r.codigo='ADMINISTRADOR'
                    """, Long.class).longValue());
            var eventos = auditoria.listar(ganador.actor().id(), ganador.estado() ? "ESTADO_USUARIO_CAMBIADO" : "ROLES_USUARIO_CAMBIADOS",
                    "USUARIO", ganador.objetivo().id(), null, null, "EXITOSO", 1, 100).items().stream()
                    .filter(e -> motivo.equals(e.motivo())).toList();
            assertEquals(1, eventos.size());
            var evento = eventos.getFirst();
            String clave = ganador.estado() ? "activo" : "rolIds";
            assertEquals(Set.of(clave), evento.antes().keySet());
            assertEquals(Set.of(clave), evento.despues().keySet());
            if (ganador.estado()) {
                assertFalse(usuarios.consultar(ganador.objetivo().id()).activo());
                assertFalse(sesiones.isActive(ganador.objetivo().jti(), ganador.objetivo().id()));
                assertEquals(Boolean.TRUE, evento.antes().get(clave));
                assertEquals(Boolean.FALSE, evento.despues().get(clave));
            } else {
                assertTrue(usuarios.consultar(ganador.objetivo().id()).roles().isEmpty());
                assertTrue(sesiones.isActive(ganador.objetivo().jti(), ganador.objetivo().id()));
                assertEquals(1, ((List<?>) evento.antes().get(clave)).size());
                assertTrue(((List<?>) evento.despues().get(clave)).isEmpty());
            }
            System.out.println("RBAC_ULTIMO_ADMIN_RONDA_" + ronda + " OK administradores=1 auditoria=1");
            // Restaurar las dos cuentas entre rondas mediante los servicios reales.
            if (ronda < 3) {
                Cuenta g = ganador.actor(), p = ganador.objetivo();
                if (ganador.estado()) {
                    usuarios.cambiarEstado(g.id(), g.jti(), p.id(), new AdminUsuarioEstadoRequest(true, "Restaurar fixture " + ronda));
                    p = nuevaSesion(p.id());
                } else {
                    roles.cambiarRoles(g.id(), g.jti(), p.id(), new AdminUsuarioRolesRequest(List.of(admin), "Restaurar fixture " + ronda));
                }
                a = g.id() == a.id() ? g : p;
                b = g.id() == b.id() ? g : p;
            }
        }
        assertEquals(2L, contar("SELECT COUNT(*) FROM users"));
        assertEquals(1L, administradores());
        System.out.println("RBAC_ULTIMO_ADMIN_CONCURRENCIA_VERIFICADA");
    }

    private Resultado competir(Cuenta a, Cuenta b, boolean estadoA, boolean estadoB, String motivo) throws Exception {
        var barrera = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var f1 = pool.submit(() -> operar(a, b, estadoA, motivo, barrera));
            var f2 = pool.submit(() -> operar(b, a, estadoB, motivo, barrera));
            var r1 = f1.get(45, TimeUnit.SECONDS);
            var r2 = f2.get(45, TimeUnit.SECONDS);
            assertNotEquals(r1.exito(), r2.exito(), "Una y solo una operacion debe confirmarse");
            var ganador = r1.exito() ? r1 : r2;
            var perdedor = r1.exito() ? r2 : r1;
            assertEquals(ganador.estado() ? "UNAUTHORIZED" : "FORBIDDEN", perdedor.codigo(),
                    "El actor perdedor debe ser revalidado despues del bloqueo");
            return ganador;
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private Resultado operar(Cuenta actor, Cuenta objetivo, boolean estado, String motivo, CyclicBarrier barrera) throws Exception {
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        barrera.await(10, TimeUnit.SECONDS);
        try {
            if (estado) usuarios.cambiarEstado(actor.id(), actor.jti(), objetivo.id(), new AdminUsuarioEstadoRequest(false, motivo));
            else roles.cambiarRoles(actor.id(), actor.jti(), objetivo.id(), new AdminUsuarioRolesRequest(List.of(), motivo));
            return new Resultado(actor, objetivo, estado, true, "OK");
        } catch (AdministracionException e) {
            return new Resultado(actor, objetivo, estado, false, e.codigo());
        }
    }

    private Cuenta crear(String sufijo, long admin) {
        String correo = "ultimo-admin-" + sufijo.toLowerCase(java.util.Locale.ROOT) + "@example.invalid";
        jdbc.update("INSERT INTO users(name,email,password,activo,created_at,updated_at) VALUES(?,?,?,1,UTC_TIMESTAMP(),UTC_TIMESTAMP())",
                "Fixture administrador " + sufijo, correo, encoder.encode(UUID.randomUUID().toString()));
        long id = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, correo);
        jdbc.update("INSERT INTO usuario_rol(usuario_id,rol_id,fecha_asignacion) VALUES(?,?,UTC_TIMESTAMP(6))", id, admin);
        return nuevaSesion(id);
    }
    private Cuenta nuevaSesion(long id) {
        String jti = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO refresh_tokens(token_hash,family_id,user_id,access_jti,access_expires_at,expires_at,created_at)
                VALUES(SHA2(?,256),?,?,?,DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 15 MINUTE),DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 1 DAY),UTC_TIMESTAMP(6))
                """, UUID.randomUUID().toString(), UUID.randomUUID().toString(), id, jti);
        return new Cuenta(id, jti);
    }
    private long administradores() {
        return contar("SELECT COUNT(*) FROM users u JOIN usuario_rol ur ON u.id=ur.usuario_id JOIN rol r ON r.idrol=ur.rol_id WHERE u.activo=1 AND r.activo=1 AND r.codigo='ADMINISTRADOR'");
    }
    private long contar(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }
}
