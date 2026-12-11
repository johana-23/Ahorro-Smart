package com.smartahorro.smart_ahorro_api.repository;

import com.smartahorro.smart_ahorro_api.entity.RolPermiso;
import com.smartahorro.smart_ahorro_api.entity.RolPermisoId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface RolPermisoRepository extends JpaRepository<RolPermiso, RolPermisoId> {
    List<RolPermiso> findAllById_RolId(Long rolId);

    // Permisos que adquiriria la cuenta si estuviera activa; solo roles activos.
    @Query(value = """
            SELECT DISTINCT p.codigo FROM usuario_rol ur
            JOIN rol r ON r.idrol = ur.rol_id
            JOIN rol_permiso rp ON rp.rol_id = r.idrol
            JOIN permiso p ON p.idpermiso = rp.permiso_id
            WHERE ur.usuario_id = :usuarioId AND r.activo = 1
            """, nativeQuery = true)
    List<String> buscarPermisosAsignadosActivos(@Param("usuarioId") Long usuarioId);

    // La union se calcula desde MySQL, no desde claims del JWT o nombres fijos de roles.
    @Query(value = """
            SELECT DISTINCT p.codigo
            FROM users u
            JOIN usuario_rol ur ON ur.usuario_id = u.id
            JOIN rol r ON r.idrol = ur.rol_id
            JOIN rol_permiso rp ON rp.rol_id = r.idrol
            JOIN permiso p ON p.idpermiso = rp.permiso_id
            WHERE u.id = :usuarioId AND u.activo = 1 AND r.activo = 1
            ORDER BY p.codigo
            """, nativeQuery = true)
    List<String> buscarPermisosEfectivos(@Param("usuarioId") Long usuarioId);
}
