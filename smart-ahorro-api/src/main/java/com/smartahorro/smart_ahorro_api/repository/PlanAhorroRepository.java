package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.PlanAhorro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlanAhorroRepository extends JpaRepository<PlanAhorro, Long> {

    List<PlanAhorro> findByEstadoPlan(String estadoPlan);

    List<PlanAhorro> findByMetaAhorroId(Long metaAhorroId);

    List<PlanAhorro> findByMetaAhorroIdAndEstadoPlan(
            Long metaAhorroId,
            String estadoPlan
    );
}