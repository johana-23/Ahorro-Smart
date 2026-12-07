
package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    long countByUsuarioIdAndEstado(Long usuarioId, String estado);

    boolean existsByUsuarioIdAndClaveDeduplicacion(
            Long usuarioId,
            String claveDeduplicacion
    );

    List<Notificacion> findByUsuarioIdOrderByFechaEnvioDesc(Long usuarioId);
}
