
package com.smartahorro.smart_ahorro_api.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.smartahorro.smart_ahorro_api.entity.Ingreso;

@Repository
public interface IngresoRepository extends JpaRepository<Ingreso, Long> {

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
