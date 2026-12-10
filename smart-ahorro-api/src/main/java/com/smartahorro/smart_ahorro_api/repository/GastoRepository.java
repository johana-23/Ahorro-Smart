package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.Gasto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

@Repository
public interface GastoRepository extends JpaRepository<Gasto, Long> {
    Optional<Gasto> findByIdAndUsuarioId(Long id, Long usuarioId);
    boolean existsByCategoriaId(Long categoriaId);
    Page<Gasto> findByUsuarioIdOrderByFechaGastoDescHoraGastoDescIdDesc(Long usuarioId, Pageable pageable);

    @Query(value = """
        SELECT * FROM gasto WHERE usuario_idusuario = :usuarioId
          AND fecha_gasto <= DATE(:ahora)
          AND (hora_gasto IS NULL OR TIMESTAMP(fecha_gasto, hora_gasto) <= :ahora)
        ORDER BY fecha_gasto DESC, hora_gasto DESC, idgasto DESC LIMIT 5
        """, nativeQuery = true)
    List<Gasto> recientes(@Param("usuarioId") Long usuarioId, @Param("ahora") LocalDateTime ahora);


    List<Gasto> findByUsuarioId(Long usuarioId);

    List<Gasto> findTop5ByUsuarioIdAndFechaGastoLessThanEqualOrderByFechaGastoDescIdDesc(Long usuarioId, LocalDate fin);

    List<Gasto> findTop5ByUsuarioIdOrderByFechaGastoDesc(Long usuarioId);

    List<Gasto> findByUsuarioIdAndFechaGastoBetween(
            Long usuarioId,
            LocalDate inicio,
            LocalDate fin
    );

    // Gastos desde el inicio del mes, sin límite de fecha final.
    List<Gasto> findByUsuarioIdAndFechaGastoGreaterThanEqual(
            Long usuarioId,
            LocalDate fecha
    );

    List<Gasto> findByUsuarioIdAndTipoGasto(
            Long usuarioId,
            String tipoGasto
    );

    // Totales por categoría dentro de un intervalo de fechas.
    @Query("""
        SELECT g.categoriaId AS categoriaId,
               SUM(g.monto) AS total
        FROM Gasto g
        WHERE g.usuarioId = :usuarioId
          AND g.fechaGasto BETWEEN :inicio AND :fin
        GROUP BY g.categoriaId
        ORDER BY SUM(g.monto) DESC
        """)
    List<CategoriaGastoResumen> obtenerTotalesPorCategoria(
            @Param("usuarioId") Long usuarioId,
            @Param("inicio") LocalDate inicio,
            @Param("fin") LocalDate fin
    );

    // Totales por categoría desde el inicio del mes, sin fecha final.
    @Query("""
        SELECT g.categoriaId AS categoriaId,
               SUM(g.monto) AS total
        FROM Gasto g
        WHERE g.usuarioId = :usuarioId
          AND g.fechaGasto >= :inicio
        GROUP BY g.categoriaId
        ORDER BY SUM(g.monto) DESC
        """)
    List<CategoriaGastoResumen> obtenerTotalesPorCategoriaDesdeFecha(
            @Param("usuarioId") Long usuarioId,
            @Param("inicio") LocalDate inicio
    );

    interface CategoriaGastoResumen {
        Long getCategoriaId();

        BigDecimal getTotal();
    }
}
