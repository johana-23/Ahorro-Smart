-- MariaDB dump 10.19  Distrib 10.4.32-MariaDB, for Win64 (AMD64)
--
-- Host: localhost    Database: smart_ahorro_ia
-- ------------------------------------------------------
-- Server version	10.4.32-MariaDB

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `ajuste_saldo_inicial`
--

DROP TABLE IF EXISTS `ajuste_saldo_inicial`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `ajuste_saldo_inicial` (
  `idajuste` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `saldo_inicial_usuario_idsaldo` bigint(20) unsigned NOT NULL,
  `usuario_responsable_id` bigint(20) unsigned NOT NULL,
  `monto_anterior` decimal(12,2) NOT NULL,
  `monto_nuevo` decimal(12,2) NOT NULL,
  `motivo` varchar(255) NOT NULL,
  `fecha_ajuste` datetime NOT NULL,
  `clave_idempotencia` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`idajuste`),
  UNIQUE KEY `uq_ajuste_idempotencia` (`clave_idempotencia`),
  KEY `idx_ajuste_saldo_fecha` (`saldo_inicial_usuario_idsaldo`,`fecha_ajuste`),
  KEY `fk_ajuste_responsable` (`usuario_responsable_id`),
  CONSTRAINT `fk_ajuste_responsable` FOREIGN KEY (`usuario_responsable_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_ajuste_saldo` FOREIGN KEY (`saldo_inicial_usuario_idsaldo`) REFERENCES `saldo_inicial_usuario` (`idsaldo`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ajuste_saldo_inicial`
--

LOCK TABLES `ajuste_saldo_inicial` WRITE;
/*!40000 ALTER TABLE `ajuste_saldo_inicial` DISABLE KEYS */;
/*!40000 ALTER TABLE `ajuste_saldo_inicial` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `analisis_financiero`
--

DROP TABLE IF EXISTS `analisis_financiero`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `analisis_financiero` (
  `idanalisis` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  `fecha_inicio_periodo` date NOT NULL,
  `fecha_fin_periodo` date NOT NULL,
  `total_ingresos` decimal(12,2) NOT NULL DEFAULT 0.00,
  `total_gastos` decimal(12,2) NOT NULL DEFAULT 0.00,
  `gastos_fijos` decimal(12,2) NOT NULL DEFAULT 0.00,
  `gastos_variables` decimal(12,2) NOT NULL DEFAULT 0.00,
  `capacidad_ahorro` decimal(12,2) NOT NULL DEFAULT 0.00,
  `fecha_analisis` datetime NOT NULL,
  PRIMARY KEY (`idanalisis`),
  KEY `idx_analisis_usuario_fecha` (`usuario_idusuario`,`fecha_analisis`),
  CONSTRAINT `fk_analisis_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `analisis_financiero`
--

LOCK TABLES `analisis_financiero` WRITE;
/*!40000 ALTER TABLE `analisis_financiero` DISABLE KEYS */;
/*!40000 ALTER TABLE `analisis_financiero` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `aporte_meta`
--

DROP TABLE IF EXISTS `aporte_meta`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `aporte_meta` (
  `idaporte` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `meta_ahorro_idmeta_ahorro` int(10) unsigned NOT NULL,
  `aporte_programado_idaporte_programado` bigint(20) unsigned DEFAULT NULL,
  `monto` decimal(12,2) NOT NULL,
  `fecha_aporte` datetime NOT NULL,
  `descripcion` varchar(200) DEFAULT NULL,
  `tipo_aporte` enum('saldo_inicial','normal','devolucion','reversion_aporte','compensacion_devolucion','ajuste_inicial_aumento','ajuste_inicial_disminucion') NOT NULL DEFAULT 'normal',
  `aporte_origen_idaporte` bigint(20) unsigned DEFAULT NULL,
  `motivo_ajuste` varchar(255) DEFAULT NULL,
  `clave_idempotencia` varchar(64) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT NULL,
  `updated_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`idaporte`),
  UNIQUE KEY `uq_aporte_idempotencia` (`clave_idempotencia`),
  KEY `idx_aporte_origen` (`aporte_origen_idaporte`),
  KEY `idx_aporte_meta_fecha` (`meta_ahorro_idmeta_ahorro`,`fecha_aporte`),
  KEY `idx_aporte_programado` (`aporte_programado_idaporte_programado`),
  CONSTRAINT `fk_aporte_meta_meta` FOREIGN KEY (`meta_ahorro_idmeta_ahorro`) REFERENCES `meta_ahorro` (`idmeta_ahorro`),
  CONSTRAINT `fk_aporte_meta_programado` FOREIGN KEY (`aporte_programado_idaporte_programado`) REFERENCES `aporte_programado` (`idaporte_programado`) ON DELETE SET NULL,
  CONSTRAINT `fk_aporte_origen` FOREIGN KEY (`aporte_origen_idaporte`) REFERENCES `aporte_meta` (`idaporte`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `aporte_meta`
--

LOCK TABLES `aporte_meta` WRITE;
/*!40000 ALTER TABLE `aporte_meta` DISABLE KEYS */;
/*!40000 ALTER TABLE `aporte_meta` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `aporte_programado`
--

DROP TABLE IF EXISTS `aporte_programado`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `aporte_programado` (
  `idaporte_programado` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `plan_ahorro_idplan` bigint(20) unsigned NOT NULL,
  `fecha_programada` date NOT NULL,
  `monto_esperado` decimal(12,2) NOT NULL,
  `estado` enum('pendiente','parcial','cumplido','vencido') NOT NULL DEFAULT 'pendiente',
  `created_at` timestamp NULL DEFAULT NULL,
  `updated_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`idaporte_programado`),
  UNIQUE KEY `uq_plan_fecha_programada` (`plan_ahorro_idplan`,`fecha_programada`),
  CONSTRAINT `fk_programado_plan` FOREIGN KEY (`plan_ahorro_idplan`) REFERENCES `plan_ahorro` (`idplan`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `aporte_programado`
--

LOCK TABLES `aporte_programado` WRITE;
/*!40000 ALTER TABLE `aporte_programado` DISABLE KEYS */;
/*!40000 ALTER TABLE `aporte_programado` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `auth_rate_limits`
--

DROP TABLE IF EXISTS `auth_rate_limits`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `auth_rate_limits` (
  `bucket_key` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `attempts` int(10) unsigned NOT NULL,
  `window_until` datetime(6) NOT NULL,
  PRIMARY KEY (`bucket_key`),
  KEY `ix_auth_limit_expiry` (`window_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `auth_rate_limits`
--

LOCK TABLES `auth_rate_limits` WRITE;
/*!40000 ALTER TABLE `auth_rate_limits` DISABLE KEYS */;
/*!40000 ALTER TABLE `auth_rate_limits` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `categoria`
--

DROP TABLE IF EXISTS `categoria`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `categoria` (
  `idcategoria` int(10) unsigned NOT NULL AUTO_INCREMENT,
  `nombre_categoria` varchar(50) NOT NULL,
  `descripcion` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`idcategoria`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `categoria`
--

LOCK TABLES `categoria` WRITE;
/*!40000 ALTER TABLE `categoria` DISABLE KEYS */;
INSERT INTO `categoria` VALUES (1,'Alimentación','Mercado, restaurantes y comidas'),(2,'Transporte','Combustible, pasajes y mantenimiento'),(3,'Servicios','Agua, luz, internet y telefonía'),(4,'Vivienda','Arriendo y gastos del hogar'),(5,'Salud','Medicamentos y consultas médicas'),(6,'Educación','Cursos, libros y materiales'),(7,'Entretenimiento','Ocio, salidas y suscripciones'),(8,'Otros','Gastos varios');
/*!40000 ALTER TABLE `categoria` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `gasto`
--

DROP TABLE IF EXISTS `gasto`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `gasto` (
  `idgasto` int(10) unsigned NOT NULL AUTO_INCREMENT,
  `descripcion` varchar(200) DEFAULT NULL,
  `monto` decimal(12,2) NOT NULL,
  `fecha_gasto` date NOT NULL,
  `tipo_gasto` enum('fijo','variable') NOT NULL DEFAULT 'variable',
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  `categoria_idcategoria` int(10) unsigned DEFAULT NULL,
  PRIMARY KEY (`idgasto`),
  KEY `fk_gasto_usuario` (`usuario_idusuario`),
  KEY `fk_gasto_categoria` (`categoria_idcategoria`),
  CONSTRAINT `fk_gasto_categoria` FOREIGN KEY (`categoria_idcategoria`) REFERENCES `categoria` (`idcategoria`) ON DELETE SET NULL,
  CONSTRAINT `fk_gasto_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `gasto`
--

LOCK TABLES `gasto` WRITE;
/*!40000 ALTER TABLE `gasto` DISABLE KEYS */;
INSERT INTO `gasto` VALUES (1,'arriendo',90000.00,'2026-11-27','fijo',4,NULL);
/*!40000 ALTER TABLE `gasto` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ingreso`
--

DROP TABLE IF EXISTS `ingreso`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `ingreso` (
  `idingreso` int(10) unsigned NOT NULL AUTO_INCREMENT,
  `descripcion` varchar(200) DEFAULT NULL,
  `monto` decimal(12,2) NOT NULL,
  `fecha_ingreso` date NOT NULL,
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  `origen_ingreso` varchar(100) DEFAULT NULL,
  PRIMARY KEY (`idingreso`),
  KEY `fk_ingreso_usuario` (`usuario_idusuario`),
  CONSTRAINT `fk_ingreso_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ingreso`
--

LOCK TABLES `ingreso` WRITE;
/*!40000 ALTER TABLE `ingreso` DISABLE KEYS */;
INSERT INTO `ingreso` VALUES (1,NULL,2000000.00,'2026-11-27',4,NULL);
/*!40000 ALTER TABLE `ingreso` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `meta_ahorro`
--

DROP TABLE IF EXISTS `meta_ahorro`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `meta_ahorro` (
  `idmeta_ahorro` int(10) unsigned NOT NULL AUTO_INCREMENT,
  `nombre_meta` varchar(100) NOT NULL,
  `monto_actual` decimal(12,2) NOT NULL DEFAULT 0.00,
  `monto_objetivo` decimal(12,2) NOT NULL,
  `fecha_inicio` date NOT NULL,
  `plazo_meses` int(11) NOT NULL,
  `estado_meta` enum('en_progreso','cumplida','cancelada') NOT NULL DEFAULT 'en_progreso',
  `imagen` varchar(255) DEFAULT NULL,
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  PRIMARY KEY (`idmeta_ahorro`),
  KEY `fk_meta_usuario` (`usuario_idusuario`),
  CONSTRAINT `fk_meta_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `meta_ahorro`
--

LOCK TABLES `meta_ahorro` WRITE;
/*!40000 ALTER TABLE `meta_ahorro` DISABLE KEYS */;
/*!40000 ALTER TABLE `meta_ahorro` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `notificacion`
--

DROP TABLE IF EXISTS `notificacion`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `notificacion` (
  `idnotificacion` int(10) unsigned NOT NULL AUTO_INCREMENT,
  `mensaje` text NOT NULL,
  `tipo_notificacion` enum('recordatorio','progreso','alerta','meta_alcanzada') NOT NULL,
  `fecha_envio` datetime NOT NULL,
  `estado` enum('leida','no_leida') NOT NULL DEFAULT 'no_leida',
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  `clave_deduplicacion` varchar(120) DEFAULT NULL,
  PRIMARY KEY (`idnotificacion`),
  UNIQUE KEY `uq_notificacion_usuario_clave` (`usuario_idusuario`,`clave_deduplicacion`),
  KEY `fk_notificacion_usuario` (`usuario_idusuario`),
  CONSTRAINT `fk_notificacion_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `notificacion`
--

LOCK TABLES `notificacion` WRITE;
/*!40000 ALTER TABLE `notificacion` DISABLE KEYS */;
/*!40000 ALTER TABLE `notificacion` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `password_reset_tokens`
--

DROP TABLE IF EXISTS `password_reset_tokens`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `password_reset_tokens` (
  `email` varchar(255) NOT NULL,
  `token` varchar(255) NOT NULL,
  `created_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `password_reset_tokens`
--

LOCK TABLES `password_reset_tokens` WRITE;
/*!40000 ALTER TABLE `password_reset_tokens` DISABLE KEYS */;
/*!40000 ALTER TABLE `password_reset_tokens` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `perfil`
--

DROP TABLE IF EXISTS `perfil`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `perfil` (
  `idperfil` int(10) unsigned NOT NULL AUTO_INCREMENT,
  `ingresos_aproximados` decimal(12,2) NOT NULL DEFAULT 0.00,
  `gastos_mensuales` decimal(12,2) NOT NULL DEFAULT 0.00,
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  PRIMARY KEY (`idperfil`),
  UNIQUE KEY `uq_perfil_usuario` (`usuario_idusuario`),
  CONSTRAINT `fk_perfil_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `perfil`
--

LOCK TABLES `perfil` WRITE;
/*!40000 ALTER TABLE `perfil` DISABLE KEYS */;
INSERT INTO `perfil` VALUES (1,2000000.00,600000.00,4);
/*!40000 ALTER TABLE `perfil` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `plan_ahorro`
--

DROP TABLE IF EXISTS `plan_ahorro`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `plan_ahorro` (
  `idplan` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `meta_ahorro_idmeta_ahorro` int(10) unsigned NOT NULL,
  `monto_sugerido` decimal(12,2) DEFAULT NULL,
  `frecuencia_sugerida` enum('semanal','quincenal','mensual') DEFAULT NULL,
  `monto_aporte` decimal(12,2) NOT NULL,
  `frecuencia` enum('semanal','quincenal','mensual') NOT NULL,
  `fecha_inicio` date NOT NULL,
  `fecha_fin` date DEFAULT NULL,
  `capacidad_ahorro_evaluada` decimal(12,2) DEFAULT NULL,
  `estado_plan` enum('activo','pausado','finalizado','cumplido') NOT NULL DEFAULT 'activo',
  `created_at` timestamp NULL DEFAULT NULL,
  `updated_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`idplan`),
  KEY `idx_plan_meta_estado` (`meta_ahorro_idmeta_ahorro`,`estado_plan`),
  CONSTRAINT `fk_plan_meta` FOREIGN KEY (`meta_ahorro_idmeta_ahorro`) REFERENCES `meta_ahorro` (`idmeta_ahorro`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `plan_ahorro`
--

LOCK TABLES `plan_ahorro` WRITE;
/*!40000 ALTER TABLE `plan_ahorro` DISABLE KEYS */;
/*!40000 ALTER TABLE `plan_ahorro` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `planta_ahorro`
--

DROP TABLE IF EXISTS `planta_ahorro`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `planta_ahorro` (
  `idplanta` int(10) unsigned NOT NULL AUTO_INCREMENT,
  `fecha_ultima_actividad` datetime NOT NULL,
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  PRIMARY KEY (`idplanta`),
  UNIQUE KEY `uq_planta_usuario` (`usuario_idusuario`),
  CONSTRAINT `fk_planta_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `planta_ahorro`
--

LOCK TABLES `planta_ahorro` WRITE;
/*!40000 ALTER TABLE `planta_ahorro` DISABLE KEYS */;
INSERT INTO `planta_ahorro` VALUES (1,'2026-11-27 03:11:37',4);
/*!40000 ALTER TABLE `planta_ahorro` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `preferencia_recordatorio`
--

DROP TABLE IF EXISTS `preferencia_recordatorio`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `preferencia_recordatorio` (
  `idpreferencia` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  `habilitado` tinyint(1) NOT NULL DEFAULT 1,
  `frecuencia` enum('diaria','semanal','mensual') NOT NULL DEFAULT 'semanal',
  `hora_preferida` time NOT NULL DEFAULT '09:00:00',
  `fecha_ultima_generacion` datetime DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT NULL,
  `updated_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`idpreferencia`),
  UNIQUE KEY `uq_preferencia_usuario` (`usuario_idusuario`),
  CONSTRAINT `fk_preferencia_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `preferencia_recordatorio`
--

LOCK TABLES `preferencia_recordatorio` WRITE;
/*!40000 ALTER TABLE `preferencia_recordatorio` DISABLE KEYS */;
/*!40000 ALTER TABLE `preferencia_recordatorio` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `recomendacion_ia`
--

DROP TABLE IF EXISTS `recomendacion_ia`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `recomendacion_ia` (
  `idrecomendacion` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `analisis_financiero_idanalisis` bigint(20) unsigned NOT NULL,
  `solicitud_ia_idsolicitud` bigint(20) unsigned NOT NULL,
  `tipo_recomendacion` varchar(80) NOT NULL,
  `titulo` varchar(150) NOT NULL,
  `descripcion` text NOT NULL,
  `justificacion` text DEFAULT NULL,
  `estado` enum('vigente','consultada','aplicada','descartada') NOT NULL DEFAULT 'vigente',
  `fecha_generacion` datetime NOT NULL,
  PRIMARY KEY (`idrecomendacion`),
  KEY `idx_recomendacion_analisis` (`analisis_financiero_idanalisis`),
  KEY `idx_recomendacion_solicitud` (`solicitud_ia_idsolicitud`),
  CONSTRAINT `fk_recomendacion_analisis` FOREIGN KEY (`analisis_financiero_idanalisis`) REFERENCES `analisis_financiero` (`idanalisis`) ON DELETE CASCADE,
  CONSTRAINT `fk_recomendacion_solicitud` FOREIGN KEY (`solicitud_ia_idsolicitud`) REFERENCES `solicitud_ia` (`idsolicitud`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `recomendacion_ia`
--

LOCK TABLES `recomendacion_ia` WRITE;
/*!40000 ALTER TABLE `recomendacion_ia` DISABLE KEYS */;
/*!40000 ALTER TABLE `recomendacion_ia` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `refresh_tokens`
--

DROP TABLE IF EXISTS `refresh_tokens`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `refresh_tokens` (
  `token_hash` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `family_id` char(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `user_id` bigint(20) unsigned NOT NULL,
  `access_jti` char(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `access_expires_at` datetime(6) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `consumed_at` datetime(6) DEFAULT NULL,
  `revoked_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`token_hash`),
  UNIQUE KEY `uq_auth_access_jti` (`access_jti`),
  KEY `ix_auth_family` (`family_id`),
  KEY `ix_auth_user` (`user_id`),
  KEY `ix_auth_expiry` (`expires_at`),
  CONSTRAINT `fk_auth_refresh_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `refresh_tokens`
--

LOCK TABLES `refresh_tokens` WRITE;
/*!40000 ALTER TABLE `refresh_tokens` DISABLE KEYS */;
/*!40000 ALTER TABLE `refresh_tokens` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `saldo_inicial_usuario`
--

DROP TABLE IF EXISTS `saldo_inicial_usuario`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `saldo_inicial_usuario` (
  `idsaldo` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  `monto_inicial_vigente` decimal(12,2) NOT NULL,
  `fecha_referencia` date NOT NULL,
  `created_at` timestamp NULL DEFAULT NULL,
  `updated_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`idsaldo`),
  UNIQUE KEY `uq_saldo_usuario` (`usuario_idusuario`),
  CONSTRAINT `fk_saldo_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `saldo_inicial_usuario`
--

LOCK TABLES `saldo_inicial_usuario` WRITE;
/*!40000 ALTER TABLE `saldo_inicial_usuario` DISABLE KEYS */;
/*!40000 ALTER TABLE `saldo_inicial_usuario` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `solicitud_ia`
--

DROP TABLE IF EXISTS `solicitud_ia`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `solicitud_ia` (
  `idsolicitud` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `usuario_idusuario` bigint(20) unsigned NOT NULL,
  `analisis_financiero_idanalisis` bigint(20) unsigned DEFAULT NULL,
  `proveedor` varchar(50) NOT NULL DEFAULT 'OpenAI',
  `modelo` varchar(100) DEFAULT NULL,
  `tipo_solicitud` varchar(80) NOT NULL,
  `estado` enum('pendiente','completada','fallida') NOT NULL DEFAULT 'pendiente',
  `tokens_entrada` int(10) unsigned DEFAULT NULL,
  `tokens_salida` int(10) unsigned DEFAULT NULL,
  `tiempo_respuesta_ms` int(10) unsigned DEFAULT NULL,
  `costo_estimado_usd` decimal(12,6) DEFAULT NULL,
  `clave_idempotencia` varchar(64) DEFAULT NULL,
  `mensaje_error` text DEFAULT NULL,
  `fecha_solicitud` datetime NOT NULL,
  PRIMARY KEY (`idsolicitud`),
  UNIQUE KEY `uq_solicitud_ia_idempotencia` (`clave_idempotencia`),
  KEY `idx_solicitud_ia_presupuesto` (`fecha_solicitud`,`estado`),
  KEY `idx_solicitud_usuario_fecha` (`usuario_idusuario`,`fecha_solicitud`),
  KEY `idx_solicitud_analisis` (`analisis_financiero_idanalisis`),
  CONSTRAINT `fk_solicitud_analisis` FOREIGN KEY (`analisis_financiero_idanalisis`) REFERENCES `analisis_financiero` (`idanalisis`) ON DELETE SET NULL,
  CONSTRAINT `fk_solicitud_usuario` FOREIGN KEY (`usuario_idusuario`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `solicitud_ia`
--

LOCK TABLES `solicitud_ia` WRITE;
/*!40000 ALTER TABLE `solicitud_ia` DISABLE KEYS */;
/*!40000 ALTER TABLE `solicitud_ia` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `users` (
  `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT,
  `name` varchar(255) NOT NULL,
  `email` varchar(255) NOT NULL,
  `email_verified_at` timestamp NULL DEFAULT NULL,
  `password` varchar(255) NOT NULL,
  `remember_token` varchar(100) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT NULL,
  `updated_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `users_email_unique` (`email`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (4,'CRISTIAN CAMILO MORENO MORA','cristiancmora1021@gmail.com',NULL,'$2a$12$MZRK/vxdPzAzhdHeGcScpeW7eHmGT.5KBp4slLj3wIMTKNmojl2aO',NULL,'2026-11-27 03:11:28','2026-11-27 03:11:28');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'smart_ahorro_ia'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-03 16:11:39
