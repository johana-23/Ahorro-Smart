package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.Rol;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

// No se exponen operaciones de borrado de roles.
public interface RolRepository extends Repository<Rol, Long> {
    long count();
    long countByActivoTrue();

    Optional<Rol> findById(Long id);
    Optional<Rol> findByCodigo(String codigo);
    List<Rol> findAllByOrderByCodigoAsc();
    <S extends Rol> S save(S rol);

    // Usar dentro de una transaccion, antes de bloquear usuarios o tokens.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rol r where r.codigo = :codigo")
    Optional<Rol> findByCodigoForUpdate(@Param("codigo") String codigo);
}
