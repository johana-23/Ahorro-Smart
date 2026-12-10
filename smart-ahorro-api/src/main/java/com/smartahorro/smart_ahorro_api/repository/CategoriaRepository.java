package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.Categoria;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    List<Categoria> findAllByOrderByNombreCategoriaAscIdAsc();
    List<Categoria> findAllByActivaTrueOrderByNombreCategoriaAscIdAsc();
    boolean existsByNombreCategoria(String nombre);
    boolean existsByNombreCategoriaAndIdNot(String nombre, Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select c from Categoria c where c.id = :id")
    Optional<Categoria> findByIdForShare(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Categoria c where c.id = :id")
    Optional<Categoria> findByIdForUpdate(@Param("id") Long id);
}
