package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.UsuarioRol;
import com.smartahorro.smart_ahorro_api.entity.Rol;
import com.smartahorro.smart_ahorro_api.entity.UsuarioRolId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface UsuarioRolRepository extends JpaRepository<UsuarioRol, UsuarioRolId> {
    List<UsuarioRol> findAllById_UsuarioId(Long usuarioId);
    List<UsuarioRol> findAllById_RolId(Long rolId);
    boolean existsById_RolId(Long rolId);

    // Solo roles activos de cuentas activas. La autenticacion se integrara en T02/T03.
    @Query(value = """
            SELECT DISTINCT r.codigo
            FROM usuario_rol ur
            JOIN users u ON u.id = ur.usuario_id
            JOIN rol r ON r.idrol = ur.rol_id
            WHERE u.id = :usuarioId AND u.activo = 1 AND r.activo = 1
            ORDER BY r.codigo
            """, nativeQuery = true)
    List<String> buscarCodigosRolesActivos(@Param("usuarioId") Long usuarioId);

    @Query(value = """
            SELECT r.* FROM usuario_rol ur
            JOIN users u ON u.id = ur.usuario_id
            JOIN rol r ON r.idrol = ur.rol_id
            WHERE u.id = :usuarioId AND u.activo = 1 AND r.activo = 1
            ORDER BY r.codigo
            """, nativeQuery = true)
    List<Rol> buscarRolesActivos(@Param("usuarioId") Long usuarioId);

    interface RolAsignado {
        Long getUsuarioId();
        Long getRolId();
        String getCodigo();
        String getNombre();
        Boolean getActivo();
    }

    // Incluye roles de cuentas inactivas y roles desactivados para gestion administrativa.
    @Query(value = """
            SELECT ur.usuario_id AS usuarioId, r.idrol AS rolId, r.codigo AS codigo,
                   r.nombre AS nombre, r.activo AS activo
            FROM usuario_rol ur JOIN rol r ON r.idrol = ur.rol_id
            WHERE ur.usuario_id IN (:usuarios) ORDER BY ur.usuario_id, r.codigo
            """, nativeQuery = true)
    List<RolAsignado> buscarRolesAsignados(@Param("usuarios") List<Long> usuarios);

    @Query(value = """
            SELECT COUNT(*) FROM usuario_rol ur
            JOIN users u ON u.id = ur.usuario_id
            JOIN rol r ON r.idrol = ur.rol_id
            WHERE r.codigo = 'ADMINISTRADOR' AND r.activo = 1 AND u.activo = 1
            """, nativeQuery = true)
    long contarAdministradoresActivos();
}
