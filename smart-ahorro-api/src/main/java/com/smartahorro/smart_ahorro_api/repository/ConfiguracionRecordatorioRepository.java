package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.ConfiguracionRecordatorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConfiguracionRecordatorioRepository extends JpaRepository<ConfiguracionRecordatorio, Long> {

    Optional<ConfiguracionRecordatorio> findByUsuarioId(Long usuarioId);

    List<ConfiguracionRecordatorio> findByActivoTrue();

    /** Metas del usuario que aún no llegan a su monto objetivo. */
    @Query(nativeQuery = true, value =
            "SELECT COUNT(*) FROM meta_ahorro WHERE usuario_idusuario = :usuarioId AND monto_actual < monto_objetivo")
    long contarMetasEnCurso(@Param("usuarioId") Long usuarioId);
}
