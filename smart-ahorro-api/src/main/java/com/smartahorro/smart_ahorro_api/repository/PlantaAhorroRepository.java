
package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.PlantaAhorro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlantaAhorroRepository extends JpaRepository<PlantaAhorro, Long> {

    Optional<PlantaAhorro> findByUsuarioId(Long usuarioId);
}
