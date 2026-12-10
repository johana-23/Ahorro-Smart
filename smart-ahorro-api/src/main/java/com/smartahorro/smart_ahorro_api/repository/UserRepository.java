package com.smartahorro.smart_ahorro_api.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.smartahorro.smart_ahorro_api.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    long countByActivoTrue();

    @org.springframework.data.jpa.repository.Query("""
            select u from User u
            where (:activo is null or u.activo = :activo)
              and (:busqueda = '' or locate(lower(:busqueda), lower(u.name)) > 0
                   or locate(lower(:busqueda), lower(u.email)) > 0)
              and (:rol = '' or exists (select ur.id.usuarioId from UsuarioRol ur, Rol r
                   where ur.id.usuarioId = u.id and ur.id.rolId = r.id and r.codigo = :rol))
            """)
    org.springframework.data.domain.Page<User> buscarAdministracion(
            @org.springframework.data.repository.query.Param("busqueda") String busqueda,
            @org.springframework.data.repository.query.Param("activo") Boolean activo,
            @org.springframework.data.repository.query.Param("rol") String rol,
            org.springframework.data.domain.Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where u.email = :email")
    Optional<User> findByEmailForUpdate(@org.springframework.data.repository.query.Param("email") String email);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
