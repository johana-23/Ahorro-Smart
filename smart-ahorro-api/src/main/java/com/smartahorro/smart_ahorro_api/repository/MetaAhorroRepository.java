
package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface MetaAhorroRepository extends JpaRepository<MetaAhorro, Long> {

    List<MetaAhorro> findByUsuarioId(Long usuarioId);

    @org.springframework.data.jpa.repository.Query(value = "SELECT COUNT(*) FROM plan_ahorro WHERE meta_ahorro_idmeta_ahorro = :metaId AND estado_plan = 'activo'", nativeQuery = true)
    long contarPlanesActivos(@org.springframework.data.repository.query.Param("metaId") Long metaId);

    Optional<MetaAhorro> findByIdAndUsuarioId(Long id, Long usuarioId);

    Page<MetaAhorro> findByUsuarioIdOrderByIdDesc(Long usuarioId, Pageable pageable);

    List<MetaAhorro> findTop3ByUsuarioIdAndEstadoMetaOrderByIdDesc(
            Long usuarioId,
            String estadoMeta
    );
}
