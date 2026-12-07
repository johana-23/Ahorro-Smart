
package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.AporteMeta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface AporteMetaRepository extends JpaRepository<AporteMeta, Long> {

    @Query("""
        SELECT COALESCE(SUM(a.monto), 0)
        FROM AporteMeta a
        WHERE a.aporteProgramadoId = :aporteProgramadoId
          AND a.tipoAporte = 'normal'
    """)
    java.math.BigDecimal sumarAportesNormales(
            @Param("aporteProgramadoId") Long aporteProgramadoId
    );

    @Query("""
        SELECT MAX(a.fechaAporte)
        FROM AporteMeta a
        WHERE a.metaAhorroId = :metaAhorroId
          AND a.tipoAporte = 'normal'
    """)
    Optional<LocalDateTime> buscarUltimoAporteNormal(
            @Param("metaAhorroId") Long metaAhorroId
    );
}

