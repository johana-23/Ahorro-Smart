package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.AuditoriaAcceso;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Sin delete ni actualizaciones explicitas; el servicio solo insertara eventos nuevos. */
public interface AuditoriaAccesoRepository extends Repository<AuditoriaAcceso, Long> {
    <S extends AuditoriaAcceso> S save(S evento);
    Page<AuditoriaAcceso> findAllByOrderByFechaDescIdDesc(Pageable pageable);

    @Query("""
            select a from AuditoriaAcceso a
            where (:actorId is null or a.actorId = :actorId)
              and (:accion = '' or a.accion = :accion)
              and (:objetivoTipo = '' or a.objetivoTipo = :objetivoTipo)
              and (:objetivoId is null or a.objetivoId = :objetivoId)
              and (:desde is null or a.fecha >= :desde)
              and (:hasta is null or a.fecha <= :hasta)
              and (:resultado = '' or a.resultado = :resultado)
            order by a.fecha desc, a.id desc
            """)
    Page<AuditoriaAcceso> buscar(@Param("actorId") Long actorId,
            @Param("accion") String accion, @Param("objetivoTipo") String objetivoTipo,
            @Param("objetivoId") Long objetivoId, @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta, @Param("resultado") String resultado,
            Pageable pageable);
}
