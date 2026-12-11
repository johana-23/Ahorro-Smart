-- SMART AHORRO | ROL-04 | Instalacion nueva RBAC | 2026-12-09.
-- Ejecutar SOLO en un esquema vacio creado y seleccionado expresamente.
-- SET @rbac_objetivo = 'nombre de la base seleccionada'; (ver README).
-- Nunca ejecutar como actualizacion de una base existente.
-- Requiere MySQL 8.0.16+ y cliente sin --force. Ante error, no reejecutar.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET SESSION time_zone='+00:00';
SET SESSION foreign_key_checks=1;
SET SESSION group_concat_max_len=65535;
DELIMITER $$
CREATE PROCEDURE rbac_rol04_instalar()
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
  IF NOT (VERSION() REGEXP '^8[.]' AND VERSION() NOT LIKE '%MariaDB%' AND (SUBSTRING_INDEX(VERSION(),'.',2) <> '8.0' OR CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(VERSION(),'.',3),'.',-1) AS UNSIGNED) >= 16))
     OR EXISTS (SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE())
     OR EXISTS (SELECT 1 FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA=DATABASE() AND NOT (ROUTINE_NAME='rbac_rol04_instalar' AND ROUTINE_TYPE='PROCEDURE'))
     OR EXISTS (SELECT 1 FROM information_schema.EVENTS WHERE EVENT_SCHEMA=DATABASE()) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Instalacion exige esquema vacio y MySQL 8.0.16+';
  END IF;
-- Tabla original: categoria
CREATE TABLE `categoria` (
  `idcategoria` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `nombre_categoria` VARCHAR(50) NOT NULL,
  `descripcion` VARCHAR(200) NULL DEFAULT NULL,
  PRIMARY KEY (`idcategoria`))
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: users
CREATE TABLE `users` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(255) NOT NULL,
  `email` VARCHAR(255) NOT NULL,
  `email_verified_at` TIMESTAMP NULL DEFAULT NULL,
  `password` VARCHAR(255) NOT NULL,
  `remember_token` VARCHAR(100) NULL DEFAULT NULL,
  `created_at` TIMESTAMP NULL DEFAULT NULL,
  `updated_at` TIMESTAMP NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE INDEX `users_email_unique` (`email` ASC))
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: gasto
CREATE TABLE `gasto` (
  `idgasto` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `descripcion` VARCHAR(200) NULL DEFAULT NULL,
  `monto` DECIMAL(12,2) NOT NULL,
  `fecha_gasto` DATE NOT NULL,
  `hora_gasto` TIME(6) NULL DEFAULT NULL,
  `tipo_gasto` ENUM('fijo', 'variable') NOT NULL DEFAULT 'variable',
  `usuario_idusuario` BIGINT UNSIGNED NOT NULL,
  `categoria_idcategoria` INT UNSIGNED NULL DEFAULT NULL,
  PRIMARY KEY (`idgasto`),
  INDEX `fk_gasto_usuario` (`usuario_idusuario` ASC),
  INDEX `fk_gasto_categoria` (`categoria_idcategoria` ASC),
  CONSTRAINT `fk_gasto_categoria`
    FOREIGN KEY (`categoria_idcategoria`)
    REFERENCES `categoria` (`idcategoria`)
    ON DELETE SET NULL,
  CONSTRAINT `fk_gasto_usuario`
    FOREIGN KEY (`usuario_idusuario`)
    REFERENCES `users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: ingreso
CREATE TABLE `ingreso` (
  `idingreso` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `descripcion` VARCHAR(200) NULL DEFAULT NULL,
  `monto` DECIMAL(12,2) NOT NULL,
  `fecha_ingreso` DATE NOT NULL,
  `hora_ingreso` TIME(6) NULL DEFAULT NULL,
  `usuario_idusuario` BIGINT UNSIGNED NOT NULL,
  `origen_ingreso` VARCHAR(100) NULL DEFAULT NULL,
  PRIMARY KEY (`idingreso`),
  INDEX `fk_ingreso_usuario` (`usuario_idusuario` ASC),
  CONSTRAINT `fk_ingreso_usuario`
    FOREIGN KEY (`usuario_idusuario`)
    REFERENCES `users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: meta_ahorro
CREATE TABLE `meta_ahorro` (
  `idmeta_ahorro` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `nombre_meta` VARCHAR(100) NOT NULL,
  `monto_actual` DECIMAL(12,2) NOT NULL DEFAULT '0.00',
  `monto_objetivo` DECIMAL(12,2) NOT NULL,
  `fecha_inicio` DATE NOT NULL,
  `plazo_meses` INT NOT NULL,
  `estado_meta` ENUM('en_progreso', 'cumplida', 'cancelada') NOT NULL DEFAULT 'en_progreso',
  `imagen` VARCHAR(255) NULL DEFAULT NULL,
  `usuario_idusuario` BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (`idmeta_ahorro`),
  INDEX `fk_meta_usuario` (`usuario_idusuario` ASC),
  CONSTRAINT `fk_meta_usuario`
    FOREIGN KEY (`usuario_idusuario`)
    REFERENCES `users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: notificacion
CREATE TABLE `notificacion` (
  `idnotificacion` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `mensaje` TEXT NOT NULL,
  `tipo_notificacion` ENUM('recordatorio', 'progreso', 'alerta', 'meta_alcanzada') NOT NULL,
  `fecha_envio` DATETIME NOT NULL,
  `estado` ENUM('leida', 'no_leida') NOT NULL DEFAULT 'no_leida',
  `usuario_idusuario` BIGINT UNSIGNED NOT NULL,
  `clave_deduplicacion` VARCHAR(120) NULL DEFAULT NULL,
  PRIMARY KEY (`idnotificacion`),
  UNIQUE KEY `uq_notificacion_usuario_clave` (`usuario_idusuario`, `clave_deduplicacion`),
  INDEX `fk_notificacion_usuario` (`usuario_idusuario` ASC),
  CONSTRAINT `fk_notificacion_usuario`
    FOREIGN KEY (`usuario_idusuario`)
    REFERENCES `users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: perfil
CREATE TABLE `perfil` (
  `idperfil` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `ingresos_aproximados` DECIMAL(12,2) NOT NULL DEFAULT '0.00',
  `gastos_mensuales` DECIMAL(12,2) NOT NULL DEFAULT '0.00',
  `compromisos_mensuales` DECIMAL(12,2) NULL DEFAULT NULL,
  `usuario_idusuario` BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (`idperfil`),
  UNIQUE INDEX `uq_perfil_usuario` (`usuario_idusuario` ASC),
  CONSTRAINT `chk_perfil_compromisos_no_negativos`
    CHECK (`compromisos_mensuales` IS NULL OR `compromisos_mensuales` >= 0),
  CONSTRAINT `fk_perfil_usuario`
    FOREIGN KEY (`usuario_idusuario`)
    REFERENCES `users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: planta_ahorro
CREATE TABLE `planta_ahorro` (
  `idplanta` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `fecha_ultima_actividad` DATETIME NOT NULL,
  `usuario_idusuario` BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (`idplanta`),
  UNIQUE INDEX `uq_planta_usuario` (`usuario_idusuario` ASC),
  CONSTRAINT `fk_planta_usuario`
    FOREIGN KEY (`usuario_idusuario`)
    REFERENCES `users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla incremental consolidada: plan_ahorro
CREATE TABLE plan_ahorro (
    idplan BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    meta_ahorro_idmeta_ahorro INT UNSIGNED NOT NULL,
    monto_sugerido DECIMAL(12,2) NULL,
    frecuencia_sugerida ENUM('semanal','quincenal','mensual') NULL,
    monto_aporte DECIMAL(12,2) NOT NULL,
    frecuencia ENUM('semanal','quincenal','mensual') NOT NULL,
    fecha_inicio DATE NOT NULL,
    fecha_fin DATE NULL,
    capacidad_ahorro_evaluada DECIMAL(12,2) NULL,
    estado_plan ENUM('activo','pausado','finalizado','cumplido')
        NOT NULL DEFAULT 'activo',
    created_at TIMESTAMP NULL DEFAULT NULL,
    updated_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (idplan),
    INDEX idx_plan_meta_estado (meta_ahorro_idmeta_ahorro, estado_plan),
    CONSTRAINT fk_plan_meta
        FOREIGN KEY (meta_ahorro_idmeta_ahorro)
        REFERENCES meta_ahorro (idmeta_ahorro)
        ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Tabla incremental consolidada: aporte_programado
CREATE TABLE aporte_programado (
    idaporte_programado BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    plan_ahorro_idplan BIGINT UNSIGNED NOT NULL,
    fecha_programada DATE NOT NULL,
    monto_esperado DECIMAL(12,2) NOT NULL,
    estado ENUM('pendiente','parcial','cumplido','vencido')
        NOT NULL DEFAULT 'pendiente',
    created_at TIMESTAMP NULL DEFAULT NULL,
    updated_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (idaporte_programado),
    UNIQUE KEY uq_plan_fecha_programada (plan_ahorro_idplan, fecha_programada),
    CONSTRAINT fk_programado_plan
        FOREIGN KEY (plan_ahorro_idplan)
        REFERENCES plan_ahorro (idplan)
        ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Tabla incremental consolidada: aporte_meta
CREATE TABLE aporte_meta (
    idaporte BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    meta_ahorro_idmeta_ahorro INT UNSIGNED NOT NULL,
    aporte_programado_idaporte_programado BIGINT UNSIGNED NULL,
    monto DECIMAL(12,2) NOT NULL,
    fecha_aporte DATETIME(6) NOT NULL,
    descripcion VARCHAR(200) NULL,
    tipo_aporte ENUM('saldo_inicial','normal','devolucion','reversion_aporte','compensacion_devolucion','ajuste_inicial_aumento','ajuste_inicial_disminucion') NOT NULL DEFAULT 'normal',
    aporte_origen_idaporte BIGINT UNSIGNED NULL,
    motivo_ajuste VARCHAR(255) NULL,
    clave_idempotencia VARCHAR(64) NULL,
    created_at TIMESTAMP NULL DEFAULT NULL,
    updated_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (idaporte),
    UNIQUE KEY uq_aporte_idempotencia (clave_idempotencia),
    INDEX idx_aporte_origen (aporte_origen_idaporte),
    CONSTRAINT chk_aporte_monto_positivo CHECK (monto > 0),
    INDEX idx_aporte_meta_fecha (meta_ahorro_idmeta_ahorro, fecha_aporte),
    INDEX idx_aporte_programado (aporte_programado_idaporte_programado),
    CONSTRAINT fk_aporte_meta_meta
        FOREIGN KEY (meta_ahorro_idmeta_ahorro)
        REFERENCES meta_ahorro (idmeta_ahorro)
        ON DELETE RESTRICT,
    CONSTRAINT fk_aporte_origen
        FOREIGN KEY (aporte_origen_idaporte) REFERENCES aporte_meta (idaporte)
        ON DELETE RESTRICT,
    CONSTRAINT fk_aporte_meta_programado
        FOREIGN KEY (aporte_programado_idaporte_programado)
        REFERENCES aporte_programado (idaporte_programado)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Tabla incremental consolidada: analisis_financiero
CREATE TABLE analisis_financiero (
    idanalisis BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_idusuario BIGINT UNSIGNED NOT NULL,
    fecha_inicio_periodo DATE NOT NULL,
    fecha_fin_periodo DATE NOT NULL,
    total_ingresos DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_gastos DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    gastos_fijos DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    gastos_variables DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    capacidad_ahorro DECIMAL(12,2) NULL DEFAULT NULL,
    fecha_analisis DATETIME NOT NULL,
    PRIMARY KEY (idanalisis),
    INDEX idx_analisis_usuario_fecha (usuario_idusuario, fecha_analisis),
    CONSTRAINT fk_analisis_usuario
        FOREIGN KEY (usuario_idusuario)
        REFERENCES users (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Tabla incremental consolidada: solicitud_ia
CREATE TABLE solicitud_ia (
    idsolicitud BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_idusuario BIGINT UNSIGNED NOT NULL,
    analisis_financiero_idanalisis BIGINT UNSIGNED NULL,
    proveedor VARCHAR(50) NOT NULL DEFAULT 'OpenAI',
    modelo VARCHAR(100) NULL,
    tipo_solicitud VARCHAR(80) NOT NULL,
    estado ENUM('pendiente','completada','fallida')
        NOT NULL DEFAULT 'pendiente',
    tokens_entrada INT UNSIGNED NULL,
    tokens_salida INT UNSIGNED NULL,
    tiempo_respuesta_ms INT UNSIGNED NULL,
    costo_estimado_usd DECIMAL(12,6) NULL,
    clave_idempotencia VARCHAR(64) NULL,
    mensaje_error TEXT NULL,
    fecha_solicitud DATETIME NOT NULL,
    PRIMARY KEY (idsolicitud),
    UNIQUE KEY uq_solicitud_ia_idempotencia (clave_idempotencia),
    INDEX idx_solicitud_ia_presupuesto (fecha_solicitud, estado),
    CONSTRAINT chk_costo_ia_no_negativo CHECK (costo_estimado_usd IS NULL OR costo_estimado_usd >= 0),
    INDEX idx_solicitud_usuario_fecha (usuario_idusuario, fecha_solicitud),
    INDEX idx_solicitud_analisis (analisis_financiero_idanalisis),
    CONSTRAINT fk_solicitud_usuario
        FOREIGN KEY (usuario_idusuario)
        REFERENCES users (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_solicitud_analisis
        FOREIGN KEY (analisis_financiero_idanalisis)
        REFERENCES analisis_financiero (idanalisis)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Tabla incremental consolidada: recomendacion_ia
CREATE TABLE recomendacion_ia (
    idrecomendacion BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    analisis_financiero_idanalisis BIGINT UNSIGNED NOT NULL,
    solicitud_ia_idsolicitud BIGINT UNSIGNED NOT NULL,
    tipo_recomendacion VARCHAR(80) NOT NULL,
    titulo VARCHAR(150) NOT NULL,
    descripcion TEXT NOT NULL,
    justificacion TEXT NULL,
    estado ENUM('vigente','consultada','aplicada','descartada')
        NOT NULL DEFAULT 'vigente',
    fecha_generacion DATETIME NOT NULL,
    PRIMARY KEY (idrecomendacion),
    INDEX idx_recomendacion_analisis (analisis_financiero_idanalisis),
    INDEX idx_recomendacion_solicitud (solicitud_ia_idsolicitud),
    CONSTRAINT fk_recomendacion_analisis
        FOREIGN KEY (analisis_financiero_idanalisis)
        REFERENCES analisis_financiero (idanalisis)
        ON DELETE CASCADE,
    CONSTRAINT fk_recomendacion_solicitud
        FOREIGN KEY (solicitud_ia_idsolicitud)
        REFERENCES solicitud_ia (idsolicitud)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Tabla nueva: saldo_inicial_usuario
CREATE TABLE saldo_inicial_usuario (
    idsaldo BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_idusuario BIGINT UNSIGNED NOT NULL,
    monto_inicial_vigente DECIMAL(12,2) NOT NULL,
    fecha_referencia DATE NOT NULL,
    fecha_hora_referencia DATETIME(6) NULL DEFAULT NULL,
    created_at TIMESTAMP NULL DEFAULT NULL,
    updated_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (idsaldo),
    UNIQUE KEY uq_saldo_usuario (usuario_idusuario),
    CONSTRAINT chk_saldo_inicial_no_negativo CHECK (monto_inicial_vigente >= 0),
    CONSTRAINT fk_saldo_usuario FOREIGN KEY (usuario_idusuario)
        REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Tabla nueva: ajuste_saldo_inicial
CREATE TABLE ajuste_saldo_inicial (
    idajuste BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    saldo_inicial_usuario_idsaldo BIGINT UNSIGNED NOT NULL,
    usuario_responsable_id BIGINT UNSIGNED NOT NULL,
    monto_anterior DECIMAL(12,2) NOT NULL,
    monto_nuevo DECIMAL(12,2) NOT NULL,
    motivo VARCHAR(255) NOT NULL,
    fecha_ajuste DATETIME NOT NULL,
    clave_idempotencia VARCHAR(64) NULL,
    PRIMARY KEY (idajuste),
    UNIQUE KEY uq_ajuste_idempotencia (clave_idempotencia),
    INDEX idx_ajuste_saldo_fecha (saldo_inicial_usuario_idsaldo, fecha_ajuste),
    CONSTRAINT chk_ajuste_saldos_no_negativos CHECK (monto_anterior >= 0 AND monto_nuevo >= 0),
    CONSTRAINT fk_ajuste_saldo FOREIGN KEY (saldo_inicial_usuario_idsaldo)
        REFERENCES saldo_inicial_usuario (idsaldo) ON DELETE RESTRICT,
    CONSTRAINT fk_ajuste_responsable FOREIGN KEY (usuario_responsable_id)
        REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Tabla nueva: preferencia_recordatorio
CREATE TABLE preferencia_recordatorio (
    idpreferencia BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_idusuario BIGINT UNSIGNED NOT NULL,
    habilitado TINYINT(1) NOT NULL DEFAULT 1,
    frecuencia ENUM('diaria','semanal','mensual') NOT NULL DEFAULT 'semanal',
    hora_preferida TIME NOT NULL DEFAULT '09:00:00',
    fecha_ultima_generacion DATETIME NULL,
    created_at TIMESTAMP NULL DEFAULT NULL,
    updated_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (idpreferencia),
    UNIQUE KEY uq_preferencia_usuario (usuario_idusuario),
    CONSTRAINT fk_preferencia_usuario FOREIGN KEY (usuario_idusuario)
        REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;



-- Infraestructura de autenticacion Spring Boot (incremental aprobado 2026-11-25).
CREATE TABLE password_reset_tokens (
    email VARCHAR(255) COLLATE utf8mb4_unicode_ci NOT NULL,
    token VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Una fila por generación; conserva hashes consumidos hasta que expire la familia.
-- revoked_at/consumed_at son la revocación persistente de refresh y access JWT.
CREATE TABLE refresh_tokens (
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    family_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    access_jti CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    access_expires_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    revoked_at DATETIME(6) NULL,
    PRIMARY KEY (token_hash),
    UNIQUE KEY uq_auth_access_jti (access_jti),
    KEY ix_auth_family (family_id),
    KEY ix_auth_user (user_id),
    KEY ix_auth_expiry (expires_at),
    CONSTRAINT fk_auth_refresh_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE auth_rate_limits (
    bucket_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    attempts INT UNSIGNED NOT NULL,
    window_until DATETIME(6) NOT NULL,
    PRIMARY KEY (bucket_key),
    KEY ix_auth_limit_expiry (window_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- T01 Ingresos y Gastos: control persistente de solicitudes de creacion.
-- Sin FK hacia ingreso/gasto: conservar la confirmacion tras eliminar el movimiento.
CREATE TABLE solicitud_movimiento (
    usuario_idusuario BIGINT UNSIGNED NOT NULL,
    clave_idempotencia CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    tipo_movimiento ENUM('ingreso', 'gasto', 'meta', 'plan') NOT NULL,
    hash_solicitud CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    movimiento_id BIGINT UNSIGNED NOT NULL,
    fecha_confirmacion DATETIME(6) NOT NULL,
    PRIMARY KEY (usuario_idusuario, clave_idempotencia),
    CONSTRAINT fk_solicitud_movimiento_usuario
        FOREIGN KEY (usuario_idusuario)
        REFERENCES users (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Catalogo compartido inicial (CategoriaSeeder.php).
-- Ejecutar secuencialmente, sin otros procesos inicializando el catalogo.
-- No se fijan IDs ni se modifican categorias existentes.
START TRANSACTION;
INSERT INTO categoria (nombre_categoria, descripcion)
SELECT c.nombre_categoria, c.descripcion
FROM (
    SELECT 'Arriendo' AS nombre_categoria, 'Pago de vivienda' AS descripcion
    UNION ALL SELECT 'Servicios públicos', 'Luz, agua, gas, internet'
    UNION ALL SELECT 'Alimentación', 'Mercado y comida'
    UNION ALL SELECT 'Transporte', 'Transporte público, gasolina'
    UNION ALL SELECT 'Entretenimiento', 'Salidas, streaming, ocio'
    UNION ALL SELECT 'Salud', 'Medicamentos, consultas'
    UNION ALL SELECT 'Educación', 'Matrícula, materiales, cursos'
    UNION ALL SELECT 'Otros', 'Gastos varios'
) AS c
WHERE NOT EXISTS (
    SELECT 1
    FROM categoria AS existente
    WHERE existente.nombre_categoria = c.nombre_categoria
);
SELECT ROW_COUNT() AS categorias_insertadas;
COMMIT;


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
CALL rbac_rol04_instalar();
DROP PROCEDURE rbac_rol04_instalar;
SELECT DATABASE() AS base_validada, (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE') AS tablas, (SELECT COUNT(*) FROM permiso) AS permisos;
SELECT r.codigo, COUNT(DISTINCT rp.permiso_id) AS permisos, COUNT(DISTINCT ur.usuario_id) AS usuarios FROM rol r LEFT JOIN rol_permiso rp ON rp.rol_id=r.idrol LEFT JOIN usuario_rol ur ON ur.rol_id=r.idrol GROUP BY r.idrol,r.codigo ORDER BY r.codigo;
SELECT COUNT(*) AS auditorias_iniciales FROM auditoria_acceso;
SELECT 'ROL04_INSTALACION_VALIDADA' AS resultado;
