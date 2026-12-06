package com.smartahorro.smart_ahorro_api.repository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class SolicitudMovimientoRepository {
    private final JdbcTemplate jdbc;
    public SolicitudMovimientoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record Solicitud(String tipo, String hash, long movimientoId) {}
    public Optional<Solicitud> buscar(long usuario, String clave) {
        return jdbc.query("SELECT tipo_movimiento, hash_solicitud, movimiento_id FROM solicitud_movimiento WHERE usuario_idusuario=? AND clave_idempotencia=?",
            (rs,n) -> new Solicitud(rs.getString(1), rs.getString(2), rs.getLong(3)), usuario, clave).stream().findFirst();
    }
    public void confirmar(long usuario, String clave, String tipo, String hash, long id, LocalDateTime ahora) {
        jdbc.update("INSERT INTO solicitud_movimiento (usuario_idusuario,clave_idempotencia,tipo_movimiento,hash_solicitud,movimiento_id,fecha_confirmacion) VALUES (?,?,?,?,?,?)",
            usuario, clave, tipo, hash, id, ahora);
    }
}
