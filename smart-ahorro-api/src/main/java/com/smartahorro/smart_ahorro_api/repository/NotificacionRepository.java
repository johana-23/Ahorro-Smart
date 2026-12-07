package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.Notificacion;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    Page<Notificacion> findByUsuarioIdOrderByFechaCreacionDescIdDesc(Long usuarioId, Pageable pageable);

    long countByUsuarioIdAndLeidaFalse(Long usuarioId);

    /** Siempre filtra por propietario: un usuario nunca obtiene notificaciones ajenas. */
    Optional<Notificacion> findByIdAndUsuarioId(Long id, Long usuarioId);

    @Modifying
    @Query("update Notificacion n set n.leida = true where n.usuarioId = :usuarioId and n.leida = false")
    int marcarTodasLeidas(@Param("usuarioId") Long usuarioId);

    /**
     * Inserta solo si el evento no existe (índice único usuario + clave_evento).
     * INSERT IGNORE no rompe la transacción del aporte si hay un duplicado.
     * Devuelve 1 si insertó, 0 si ya existía.
     */
    @Modifying
    @Query(nativeQuery = true, value =
            "INSERT IGNORE INTO notificacion (usuario_idusuario, meta_ahorro_idmeta_ahorro, tipo, clave_evento, "
          + "titulo, mensaje, monto_ahorrado, dias_empleados, estado_cumplimiento, leida, fecha_creacion) "
          + "VALUES (:usuarioId, :metaId, :tipo, :claveEvento, :titulo, :mensaje, :montoAhorrado, "
          + ":diasEmpleados, :estadoCumplimiento, 0, :fecha)")
    int insertarSiNoExiste(@Param("usuarioId") Long usuarioId,
                           @Param("metaId") Long metaId,
                           @Param("tipo") String tipo,
                           @Param("claveEvento") String claveEvento,
                           @Param("titulo") String titulo,
                           @Param("mensaje") String mensaje,
                           @Param("montoAhorrado") BigDecimal montoAhorrado,
                           @Param("diasEmpleados") Integer diasEmpleados,
                           @Param("estadoCumplimiento") String estadoCumplimiento,
                           @Param("fecha") LocalDateTime fecha);
}
