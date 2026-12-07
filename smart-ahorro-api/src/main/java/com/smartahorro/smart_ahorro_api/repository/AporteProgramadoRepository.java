
package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.AporteProgramado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface AporteProgramadoRepository extends JpaRepository<AporteProgramado, Long> {

    List<AporteProgramado> findByEstado(String estado);

    List<AporteProgramado> findByFechaProgramadaLessThanEqualAndEstadoIn(
            LocalDate fecha,
            List<String> estados
    );

    List<AporteProgramado> findByPlanAhorroId(Long planAhorroId);
}
