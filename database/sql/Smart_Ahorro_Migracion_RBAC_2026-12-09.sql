-- SMART AHORRO | ROL-04 | Migracion incremental RBAC (21 -> 26 tablas).
-- Solo para despliegue coordinado tras validar el backend RBAC; no ejecutar en main estable.
-- Requiere respaldo verificado, servidores detenidos, cliente sin --force y base seleccionada.
-- SET @rbac_objetivo = 'nombre de la base seleccionada'; (ver README).
-- DDL de MySQL no es totalmente reversible: ante error, detenerse; no reejecutar.
-- Eliminar exclusivamente la rutina auxiliar al finalizar con exito.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET SESSION time_zone='+00:00';
SET SESSION foreign_key_checks=1;
SET SESSION group_concat_max_len=65535;
DELIMITER $$
CREATE PROCEDURE rbac_rol04_migrar()
SQL SECURITY INVOKER
BEGIN
  DECLARE v_usuarios BIGINT UNSIGNED;
  DECLARE v_rol_usuario BIGINT UNSIGNED;
  DECLARE v_rol_admin BIGINT UNSIGNED;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
  IF @rbac_objetivo IS NULL OR BINARY @rbac_objetivo <> BINARY DATABASE()
     OR DATABASE() NOT IN ('smart_ahorro_ia','smart_ahorro_ia_test','smart_ahorro_ia_rbac_test') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Base no autorizada o falta SET @rbac_objetivo';
  END IF;
  IF NOT COALESCE((
    (VERSION() REGEXP '^8[.]' AND VERSION() NOT LIKE '%MariaDB%' AND (SUBSTRING_INDEX(VERSION(),'.',2) <> '8.0' OR CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(VERSION(),'.',3),'.',-1) AS UNSIGNED) >= 16))
    AND (SELECT GROUP_CONCAT(TABLE_NAME ORDER BY TABLE_NAME SEPARATOR ',') FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE') = 'ajuste_saldo_inicial,analisis_financiero,aporte_meta,aporte_programado,auth_rate_limits,categoria,gasto,ingreso,meta_ahorro,notificacion,password_reset_tokens,perfil,plan_ahorro,planta_ahorro,preferencia_recordatorio,recomendacion_ia,refresh_tokens,saldo_inicial_usuario,solicitud_ia,solicitud_movimiento,users'
    AND (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND (TABLE_TYPE <> 'BASE TABLE' OR ENGINE <> 'InnoDB' OR TABLE_COLLATION <> 'utf8mb4_unicode_ci')) = 0
    AND (SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND REFERENCED_TABLE_SCHEMA IS NOT NULL AND REFERENCED_TABLE_SCHEMA <> DATABASE()) = 0
    AND (SELECT COUNT(*) FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA=DATABASE() AND NOT (ROUTINE_NAME='rbac_rol04_migrar' AND ROUTINE_TYPE='PROCEDURE')) = 0
    AND (SELECT COUNT(*) FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA=DATABASE()) = 0
    AND (SELECT COUNT(*) FROM information_schema.EVENTS WHERE EVENT_SCHEMA=DATABASE()) = 0
    AND (SELECT COUNT(*) FROM categoria) = 8
    AND (SELECT COUNT(DISTINCT nombre_categoria) FROM categoria WHERE nombre_categoria IN ('Arriendo','Servicios públicos','Alimentación','Transporte','Entretenimiento','Salud','Educación','Otros')) = 8
    AND (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND ((TABLE_NAME='users' AND COLUMN_NAME='id' AND COLUMN_TYPE='bigint unsigned' AND COLUMN_KEY='PRI') OR (TABLE_NAME='categoria' AND COLUMN_NAME='idcategoria' AND COLUMN_TYPE='int unsigned' AND COLUMN_KEY='PRI') OR (TABLE_NAME='categoria' AND COLUMN_NAME='nombre_categoria' AND COLUMN_TYPE='varchar(50)' AND COLLATION_NAME='utf8mb4_unicode_ci'))) = 3
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='ajuste_saldo_inicial') = 'clave_idempotencia,fecha_ajuste,idajuste,monto_anterior,monto_nuevo,motivo,saldo_inicial_usuario_idsaldo,usuario_responsable_id'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='ajuste_saldo_inicial' AND INDEX_NAME='PRIMARY') = 'idajuste'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='analisis_financiero') = 'capacidad_ahorro,fecha_analisis,fecha_fin_periodo,fecha_inicio_periodo,gastos_fijos,gastos_variables,idanalisis,total_gastos,total_ingresos,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='analisis_financiero' AND INDEX_NAME='PRIMARY') = 'idanalisis'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='aporte_meta') = 'aporte_origen_idaporte,aporte_programado_idaporte_programado,clave_idempotencia,created_at,descripcion,fecha_aporte,idaporte,meta_ahorro_idmeta_ahorro,monto,motivo_ajuste,tipo_aporte,updated_at'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='aporte_meta' AND INDEX_NAME='PRIMARY') = 'idaporte'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='aporte_programado') = 'created_at,estado,fecha_programada,idaporte_programado,monto_esperado,plan_ahorro_idplan,updated_at'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='aporte_programado' AND INDEX_NAME='PRIMARY') = 'idaporte_programado'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='auth_rate_limits') = 'attempts,bucket_key,window_until'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='auth_rate_limits' AND INDEX_NAME='PRIMARY') = 'bucket_key'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='categoria') = 'descripcion,idcategoria,nombre_categoria'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='categoria' AND INDEX_NAME='PRIMARY') = 'idcategoria'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='gasto') = 'categoria_idcategoria,descripcion,fecha_gasto,hora_gasto,idgasto,monto,tipo_gasto,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='gasto' AND INDEX_NAME='PRIMARY') = 'idgasto'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='ingreso') = 'descripcion,fecha_ingreso,hora_ingreso,idingreso,monto,origen_ingreso,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='ingreso' AND INDEX_NAME='PRIMARY') = 'idingreso'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='meta_ahorro') = 'estado_meta,fecha_inicio,idmeta_ahorro,imagen,monto_actual,monto_objetivo,nombre_meta,plazo_meses,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='meta_ahorro' AND INDEX_NAME='PRIMARY') = 'idmeta_ahorro'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='notificacion') = 'clave_deduplicacion,estado,fecha_envio,idnotificacion,mensaje,tipo_notificacion,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='notificacion' AND INDEX_NAME='PRIMARY') = 'idnotificacion'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='password_reset_tokens') = 'created_at,email,token'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='password_reset_tokens' AND INDEX_NAME='PRIMARY') = 'email'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='perfil') = 'compromisos_mensuales,gastos_mensuales,idperfil,ingresos_aproximados,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='perfil' AND INDEX_NAME='PRIMARY') = 'idperfil'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='plan_ahorro') = 'capacidad_ahorro_evaluada,created_at,estado_plan,fecha_fin,fecha_inicio,frecuencia,frecuencia_sugerida,idplan,meta_ahorro_idmeta_ahorro,monto_aporte,monto_sugerido,updated_at'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='plan_ahorro' AND INDEX_NAME='PRIMARY') = 'idplan'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='planta_ahorro') = 'fecha_ultima_actividad,idplanta,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='planta_ahorro' AND INDEX_NAME='PRIMARY') = 'idplanta'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='preferencia_recordatorio') = 'created_at,fecha_ultima_generacion,frecuencia,habilitado,hora_preferida,idpreferencia,updated_at,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='preferencia_recordatorio' AND INDEX_NAME='PRIMARY') = 'idpreferencia'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='recomendacion_ia') = 'analisis_financiero_idanalisis,descripcion,estado,fecha_generacion,idrecomendacion,justificacion,solicitud_ia_idsolicitud,tipo_recomendacion,titulo'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='recomendacion_ia' AND INDEX_NAME='PRIMARY') = 'idrecomendacion'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='refresh_tokens') = 'access_expires_at,access_jti,consumed_at,created_at,expires_at,family_id,revoked_at,token_hash,user_id'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='refresh_tokens' AND INDEX_NAME='PRIMARY') = 'token_hash'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='saldo_inicial_usuario') = 'created_at,fecha_hora_referencia,fecha_referencia,idsaldo,monto_inicial_vigente,updated_at,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='saldo_inicial_usuario' AND INDEX_NAME='PRIMARY') = 'idsaldo'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='solicitud_ia') = 'analisis_financiero_idanalisis,clave_idempotencia,costo_estimado_usd,estado,fecha_solicitud,idsolicitud,mensaje_error,modelo,proveedor,tiempo_respuesta_ms,tipo_solicitud,tokens_entrada,tokens_salida,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='solicitud_ia' AND INDEX_NAME='PRIMARY') = 'idsolicitud'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='solicitud_movimiento') = 'clave_idempotencia,fecha_confirmacion,hash_solicitud,movimiento_id,tipo_movimiento,usuario_idusuario'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='solicitud_movimiento' AND INDEX_NAME='PRIMARY') = 'usuario_idusuario,clave_idempotencia'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY COLUMN_NAME SEPARATOR ',') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='users') = 'created_at,email,email_verified_at,id,name,password,remember_token,updated_at'
    AND (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='users' AND INDEX_NAME='PRIMARY') = 'id'
  ),0) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Esquema de origen incompatible o migracion ya iniciada';
  END IF;
  SELECT COUNT(*) INTO v_usuarios FROM users;
  -- DDL con commits implicitos: no ejecutar con el servicio en marcha.
  ALTER TABLE users ADD COLUMN activo TINYINT(1) NOT NULL DEFAULT 1,
    ADD CONSTRAINT chk_users_activo CHECK (activo IN (0,1));
  ALTER TABLE categoria ADD COLUMN activa TINYINT(1) NOT NULL DEFAULT 1,
    ADD CONSTRAINT chk_categoria_activa CHECK (activa IN (0,1)),
    ADD CONSTRAINT uq_categoria_nombre UNIQUE (nombre_categoria);
  CREATE TABLE rol (
    idrol BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(50) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(255) NULL,
    activo TINYINT(1) NOT NULL DEFAULT 1,
    protegido TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (idrol), UNIQUE KEY uq_rol_codigo (codigo),
    CONSTRAINT chk_rol_activo CHECK (activo IN (0,1)),
    CONSTRAINT chk_rol_protegido CHECK (protegido IN (0,1))
  ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
  CREATE TABLE permiso (
    idpermiso BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(255) NOT NULL,
    modulo VARCHAR(50) NOT NULL,
    PRIMARY KEY (idpermiso), UNIQUE KEY uq_permiso_codigo (codigo)
  ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
  CREATE TABLE usuario_rol (
    usuario_id BIGINT UNSIGNED NOT NULL, rol_id BIGINT UNSIGNED NOT NULL,
    fecha_asignacion DATETIME(6) NOT NULL,
    PRIMARY KEY (usuario_id,rol_id), KEY ix_usuario_rol_inverso (rol_id,usuario_id),
    CONSTRAINT fk_usuario_rol_usuario FOREIGN KEY (usuario_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_usuario_rol_rol FOREIGN KEY (rol_id) REFERENCES rol(idrol) ON DELETE RESTRICT
  ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
  CREATE TABLE rol_permiso (
    rol_id BIGINT UNSIGNED NOT NULL, permiso_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (rol_id,permiso_id), KEY ix_rol_permiso_inverso (permiso_id,rol_id),
    CONSTRAINT fk_rol_permiso_rol FOREIGN KEY (rol_id) REFERENCES rol(idrol) ON DELETE RESTRICT,
    CONSTRAINT fk_rol_permiso_permiso FOREIGN KEY (permiso_id) REFERENCES permiso(idpermiso) ON DELETE RESTRICT
  ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
  CREATE TABLE auditoria_acceso (
    idauditoria BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    actor_id BIGINT UNSIGNED NULL,
    accion VARCHAR(60) NOT NULL,
    objetivo_tipo VARCHAR(40) NOT NULL,
    objetivo_id BIGINT UNSIGNED NOT NULL,
    antes JSON NULL, despues JSON NULL,
    motivo VARCHAR(255) NULL,
    fecha DATETIME(6) NOT NULL,
    origen VARCHAR(20) NOT NULL,
    resultado VARCHAR(20) NOT NULL,
    PRIMARY KEY (idauditoria), KEY ix_auditoria_fecha (fecha,idauditoria),
    KEY ix_auditoria_actor_fecha (actor_id,fecha), KEY ix_auditoria_objetivo (objetivo_tipo,objetivo_id),
    CONSTRAINT fk_auditoria_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE RESTRICT
  ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
  -- Semilla transaccional de una sola ejecucion. No restablecer roles en reejecuciones.
  START TRANSACTION;
  INSERT INTO permiso(codigo,nombre,descripcion,modulo) VALUES
    ('FIN_DASHBOARD','Dashboard financiero','Dashboard, planta y semaforo','FINANZAS'),
    ('FIN_PERFIL','Perfil financiero','Consultar y actualizar perfil financiero propio','FINANZAS'),
    ('FIN_SALDO','Saldo inicial','Configurar y ajustar saldo inicial propio','FINANZAS'),
    ('FIN_INGRESOS','Ingresos','Gestionar ingresos propios','FINANZAS'),
    ('FIN_GASTOS','Gastos','Gestionar gastos propios y consultar categorias activas','FINANZAS'),
    ('FIN_METAS','Metas','Gestionar metas e imagenes propias','FINANZAS'),
    ('FIN_PLANES','Planes de ahorro','Gestionar planes y cuotas propias','FINANZAS'),
    ('FIN_APORTES','Aportes','Gestionar aportes y operaciones auditables propias','FINANZAS'),
    ('FIN_SIMULACIONES','Simulaciones','Consultar y realizar simulaciones propias','FINANZAS'),
    ('FIN_NOTIFICACIONES','Notificaciones','Gestionar notificaciones y preferencias propias','FINANZAS'),
    ('FIN_ANALISIS','Analisis financiero','Consultar analisis y recomendaciones deterministas','FINANZAS'),
    ('FIN_HISTORIAL','Historial','Consultar y exportar historial propio','FINANZAS'),
    ('FIN_REPORTES','Reportes','Consultar y exportar reportes propios','FINANZAS'),
    ('ADM_ESTADISTICAS','Estadisticas administrativas','Consultar estadisticas de cuentas y roles','ADMINISTRACION'),
    ('ADM_USUARIOS_LEER','Consultar usuarios','Consultar cuentas y roles asignados','ADMINISTRACION'),
    ('ADM_USUARIOS_ESTADO','Estado de cuentas','Activar y desactivar cuentas autorizadas','ADMINISTRACION'),
    ('ADM_ROLES_LEER','Consultar roles','Consultar roles y permisos asociados','ADMINISTRACION'),
    ('ADM_ROLES_GESTIONAR','Gestionar roles','Crear y editar roles personalizados','ADMINISTRACION'),
    ('ADM_PERMISOS_LEER','Consultar permisos','Consultar catalogo de permisos','ADMINISTRACION'),
    ('ADM_PERMISOS_GESTIONAR','Configurar permisos','Configurar permisos de roles personalizados','ADMINISTRACION'),
    ('ADM_ASIGNAR_ROLES','Asignar roles','Asignar o retirar roles autorizados','ADMINISTRACION'),
    ('ADM_CATEGORIAS','Gestionar categorias','Administrar catalogo de categorias','ADMINISTRACION'),
    ('ADM_AUDITORIA','Consultar auditoria','Consultar historial administrativo','ADMINISTRACION');
  INSERT INTO rol(codigo,nombre,descripcion,activo,protegido,created_at,updated_at) VALUES
    ('ADMINISTRADOR','Administrador','Gestion de la plataforma',1,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6)),
    ('USUARIO','Usuario financiero','Gestion de finanzas propias',1,1,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6));
  SELECT idrol INTO v_rol_usuario FROM rol WHERE codigo='USUARIO';
  SELECT idrol INTO v_rol_admin FROM rol WHERE codigo='ADMINISTRADOR';
  INSERT INTO rol_permiso(rol_id,permiso_id) SELECT v_rol_usuario,idpermiso FROM permiso WHERE codigo IN ('FIN_DASHBOARD','FIN_PERFIL','FIN_SALDO','FIN_INGRESOS','FIN_GASTOS','FIN_METAS','FIN_PLANES','FIN_APORTES','FIN_SIMULACIONES','FIN_NOTIFICACIONES','FIN_ANALISIS','FIN_HISTORIAL','FIN_REPORTES');
  INSERT INTO rol_permiso(rol_id,permiso_id) SELECT v_rol_admin,idpermiso FROM permiso WHERE codigo IN ('ADM_ESTADISTICAS','ADM_USUARIOS_LEER','ADM_USUARIOS_ESTADO','ADM_ROLES_LEER','ADM_ROLES_GESTIONAR','ADM_PERMISOS_LEER','ADM_PERMISOS_GESTIONAR','ADM_ASIGNAR_ROLES','ADM_CATEGORIAS','ADM_AUDITORIA');
  INSERT INTO usuario_rol(usuario_id,rol_id,fecha_asignacion) SELECT id,v_rol_usuario,UTC_TIMESTAMP(6) FROM users;
  INSERT INTO auditoria_acceso(actor_id,accion,objetivo_tipo,objetivo_id,antes,despues,motivo,fecha,origen,resultado)
    SELECT NULL,'ROL_BASE_CREADO','ROL',r.idrol,NULL,JSON_OBJECT('codigo',r.codigo,'protegido',r.protegido,'activo',r.activo,'permisos',(SELECT JSON_ARRAYAGG(p.codigo) FROM rol_permiso rp JOIN permiso p ON p.idpermiso=rp.permiso_id WHERE rp.rol_id=r.idrol)), 'Migracion inicial ROL-04',UTC_TIMESTAMP(6),'SISTEMA','EXITOSO' FROM rol r;
  INSERT INTO auditoria_acceso(actor_id,accion,objetivo_tipo,objetivo_id,antes,despues,motivo,fecha,origen,resultado)
    SELECT NULL,'ROL_INICIAL_ASIGNADO','USUARIO',usuario_id,JSON_OBJECT('roles',JSON_ARRAY()),JSON_OBJECT('roles',JSON_ARRAY('USUARIO')),'Migracion de cuenta existente',UTC_TIMESTAMP(6),'SISTEMA','EXITOSO' FROM usuario_rol;
  IF (SELECT COUNT(*) FROM permiso) <> 23 OR (SELECT COUNT(*) FROM rol WHERE activo=1 AND protegido=1) <> 2
     OR (SELECT COUNT(*) FROM rol_permiso WHERE rol_id=v_rol_usuario) <> 13
     OR (SELECT COUNT(*) FROM rol_permiso WHERE rol_id=v_rol_admin) <> 10
     OR (SELECT COUNT(*) FROM usuario_rol WHERE rol_id=v_rol_usuario) <> v_usuarios
     OR (SELECT COUNT(*) FROM usuario_rol WHERE rol_id=v_rol_admin) <> 0
     OR (SELECT COUNT(*) FROM auditoria_acceso) <> v_usuarios+2
     OR (SELECT COUNT(*) FROM users WHERE activo=1) <> v_usuarios
     OR (SELECT COUNT(*) FROM categoria WHERE activa=1) <> 8
     OR (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE') <> 26 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Conteos RBAC inesperados';
  END IF;
  COMMIT;
END$$
DELIMITER ;
CALL rbac_rol04_migrar();
DROP PROCEDURE rbac_rol04_migrar;
SELECT DATABASE() AS base_validada, (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE') AS tablas, (SELECT COUNT(*) FROM permiso) AS permisos;
SELECT r.codigo, COUNT(DISTINCT rp.permiso_id) AS permisos, COUNT(DISTINCT ur.usuario_id) AS usuarios FROM rol r LEFT JOIN rol_permiso rp ON rp.rol_id=r.idrol LEFT JOIN usuario_rol ur ON ur.rol_id=r.idrol GROUP BY r.idrol,r.codigo ORDER BY r.codigo;
SELECT COUNT(*) AS auditorias_iniciales FROM auditoria_acceso;
SELECT 'ROL04_MIGRACION_VALIDADA' AS resultado;
