package com.smartahorro.smart_ahorro_api.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.smartahorro.smart_ahorro_api.entity.Ingreso;

@Repository
public interface IngresoRepository extends JpaRepository<Ingreso, Long> {
    Optional<Ingreso> findByIdAndUsuarioId(Long id, Long usuarioId);
    Page<Ingreso> findByUsuarioIdOrderByFechaIngresoDescHoraIngresoDescIdDesc(Long usuarioId, Pageable pageable);

    @Query(value = """
        SELECT * FROM ingreso WHERE usuario_idusuario = :usuarioId
          AND fecha_ingreso <= DATE(:ahora)
          AND (hora_ingreso IS NULL OR TIMESTAMP(fecha_ingreso, hora_ingreso) <= :ahora)
        ORDER BY fecha_ingreso DESC, hora_ingreso DESC, idingreso DESC LIMIT 5
        """, nativeQuery = true)
    List<Ingreso> recientes(@Param("usuarioId") Long usuarioId, @Param("ahora") LocalDateTime ahora);


    List<Ingreso> findByUsuarioId(Long usuarioId);

    List<Ingreso> findTop5ByUsuarioIdAndFechaIngresoLessThanEqualOrderByFechaIngresoDescIdDesc(Long usuarioId, LocalDate fin);

    List<Ingreso> findTop5ByUsuarioIdOrderByFechaIngresoDesc(Long usuarioId);

    List<Ingreso> findByUsuarioIdAndFechaIngresoBetween(
            Long usuarioId,
            LocalDate inicio,
            LocalDate fin
    );

    // Ingresos desde el inicio del mes, sin límite de fecha final.
    List<Ingreso> findByUsuarioIdAndFechaIngresoGreaterThanEqual(
            Long usuarioId,
            LocalDate fecha
    );
}
