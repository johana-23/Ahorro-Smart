-- SMART AHORRO | ESQUEMA CONSOLIDADO | 2026-12-05 | Revision T01 Ingresos y Gastos

-- Instalaciones NUEVAS en una base vacia (MySQL 8.0.16+).
-- NO usar para actualizar instalaciones existentes: CREATE IF NOT EXISTS
-- tablas de autenticacion pertenecen a la API Spring Boot, no al framework Laravel.

CREATE DATABASE IF NOT EXISTS smart_ahorro_ia CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE smart_ahorro_ia;
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;



-- Tabla original: categoria
CREATE TABLE IF NOT EXISTS `smart_ahorro_ia`.`categoria` (
  `idcategoria` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `nombre_categoria` VARCHAR(50) NOT NULL,
  `descripcion` VARCHAR(200) NULL DEFAULT NULL,
  PRIMARY KEY (`idcategoria`))
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: users
CREATE TABLE IF NOT EXISTS `smart_ahorro_ia`.`users` (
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
CREATE TABLE IF NOT EXISTS `smart_ahorro_ia`.`gasto` (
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
    REFERENCES `smart_ahorro_ia`.`categoria` (`idcategoria`)
    ON DELETE SET NULL,
  CONSTRAINT `fk_gasto_usuario`
    FOREIGN KEY (`usuario_idusuario`)
    REFERENCES `smart_ahorro_ia`.`users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: ingreso
CREATE TABLE IF NOT EXISTS `smart_ahorro_ia`.`ingreso` (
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
    REFERENCES `smart_ahorro_ia`.`users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: meta_ahorro
CREATE TABLE IF NOT EXISTS `smart_ahorro_ia`.`meta_ahorro` (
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
    REFERENCES `smart_ahorro_ia`.`users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: notificacion
CREATE TABLE IF NOT EXISTS `smart_ahorro_ia`.`notificacion` (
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
    REFERENCES `smart_ahorro_ia`.`users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: perfil
CREATE TABLE IF NOT EXISTS `smart_ahorro_ia`.`perfil` (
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
    REFERENCES `smart_ahorro_ia`.`users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla original: planta_ahorro
CREATE TABLE IF NOT EXISTS `smart_ahorro_ia`.`planta_ahorro` (
  `idplanta` INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `fecha_ultima_actividad` DATETIME NOT NULL,
  `usuario_idusuario` BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (`idplanta`),
  UNIQUE INDEX `uq_planta_usuario` (`usuario_idusuario` ASC),
  CONSTRAINT `fk_planta_usuario`
    FOREIGN KEY (`usuario_idusuario`)
    REFERENCES `smart_ahorro_ia`.`users` (`id`)
    ON DELETE CASCADE)
ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci;


-- Tabla incremental consolidada: plan_ahorro
CREATE TABLE IF NOT EXISTS plan_ahorro (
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
CREATE TABLE IF NOT EXISTS aporte_programado (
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
CREATE TABLE IF NOT EXISTS aporte_meta (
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
CREATE TABLE IF NOT EXISTS analisis_financiero (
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
CREATE TABLE IF NOT EXISTS solicitud_ia (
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
CREATE TABLE IF NOT EXISTS recomendacion_ia (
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
CREATE TABLE IF NOT EXISTS saldo_inicial_usuario (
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
CREATE TABLE IF NOT EXISTS ajuste_saldo_inicial (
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
CREATE TABLE IF NOT EXISTS preferencia_recordatorio (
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
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    email VARCHAR(255) COLLATE utf8mb4_unicode_ci NOT NULL,
    token VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Una fila por generación; conserva hashes consumidos hasta que expire la familia.
-- revoked_at/consumed_at son la revocación persistente de refresh y access JWT.
CREATE TABLE IF NOT EXISTS refresh_tokens (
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

CREATE TABLE IF NOT EXISTS auth_rate_limits (
    bucket_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    attempts INT UNSIGNED NOT NULL,
    window_until DATETIME(6) NOT NULL,
    PRIMARY KEY (bucket_key),
    KEY ix_auth_limit_expiry (window_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- T01 Ingresos y Gastos: control persistente de solicitudes de creacion.
-- Sin FK hacia ingreso/gasto: conservar la confirmacion tras eliminar el movimiento.
CREATE TABLE IF NOT EXISTS smart_ahorro_ia.solicitud_movimiento (
    usuario_idusuario BIGINT UNSIGNED NOT NULL,
    clave_idempotencia CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    tipo_movimiento ENUM('ingreso', 'gasto', 'meta', 'plan') NOT NULL,
    hash_solicitud CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    movimiento_id BIGINT UNSIGNED NOT NULL,
    fecha_confirmacion DATETIME(6) NOT NULL,
    PRIMARY KEY (usuario_idusuario, clave_idempotencia),
    CONSTRAINT fk_solicitud_movimiento_usuario
        FOREIGN KEY (usuario_idusuario)
        REFERENCES smart_ahorro_ia.users (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Catalogo compartido inicial (CategoriaSeeder.php).
-- Ejecutar secuencialmente, sin otros procesos inicializando el catalogo.
-- No se fijan IDs ni se modifican categorias existentes.
START TRANSACTION;
INSERT INTO smart_ahorro_ia.categoria (nombre_categoria, descripcion)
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
    FROM smart_ahorro_ia.categoria AS existente
    WHERE existente.nombre_categoria = c.nombre_categoria
);
SELECT ROW_COUNT() AS categorias_insertadas;
COMMIT;

-- Verificacion de estructura (solo lectura).
SELECT COUNT(*) AS total_tablas
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = 'smart_ahorro_ia' AND TABLE_TYPE = 'BASE TABLE';

SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'smart_ahorro_ia'
AND ((TABLE_NAME = 'saldo_inicial_usuario' AND COLUMN_NAME = 'fecha_hora_referencia')
  OR (TABLE_NAME = 'ingreso' AND COLUMN_NAME = 'hora_ingreso')
  OR (TABLE_NAME = 'gasto' AND COLUMN_NAME = 'hora_gasto')
  OR (TABLE_NAME = 'aporte_meta' AND COLUMN_NAME = 'fecha_aporte'))
ORDER BY TABLE_NAME;

-- Verificacion adicional T01 (solo lectura).
SELECT COUNT(*) AS total_categorias FROM smart_ahorro_ia.categoria;
SELECT COUNT(*) AS total_solicitudes FROM smart_ahorro_ia.solicitud_movimiento;
