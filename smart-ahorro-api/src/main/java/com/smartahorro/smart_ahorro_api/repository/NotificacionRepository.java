
package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.Notificacion;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    long countByUsuarioIdAndEstado(Long usuarioId, String estado);

    Page<Notificacion> findByUsuarioIdOrderByFechaEnvioDescIdDesc(Long usuarioId, Pageable pageable);

    Page<Notificacion> findByUsuarioIdAndEstadoOrderByFechaEnvioDescIdDesc(
            Long usuarioId, String estado, Pageable pageable);

    Optional<Notificacion> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<Notificacion> findByUsuarioIdAndClaveDeduplicacion(Long usuarioId, String claveDeduplicacion);
}
