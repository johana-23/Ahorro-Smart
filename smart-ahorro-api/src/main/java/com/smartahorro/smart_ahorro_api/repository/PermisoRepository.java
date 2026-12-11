package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.Permiso;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Catalogo de solo lectura. La semilla SQL es la fuente de permisos disponibles. */
public interface PermisoRepository extends Repository<Permiso, Long> {
    Optional<Permiso> findById(Long id);
    Optional<Permiso> findByCodigo(String codigo);
    List<Permiso> findAllByOrderByModuloAscCodigoAsc();
    List<Permiso> findAllById(Iterable<Long> ids);
}
