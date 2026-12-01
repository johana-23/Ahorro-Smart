
package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MetaAhorroRepository extends JpaRepository<MetaAhorro, Long> {

    List<MetaAhorro> findByUsuarioId(Long usuarioId);

    List<MetaAhorro> findTop3ByUsuarioIdAndEstadoMetaOrderByIdDesc(
            Long usuarioId,
            String estadoMeta
    );
}
