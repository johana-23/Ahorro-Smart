# Seguridad, validaciones y excepciones

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Controles implementados

| Control | Implementación |
| --- | --- |
| Autenticación | JWT RS256, access token 15 minutos, renovación revocable; claves PEM externas; contraseña codificada mediante PasswordEncoder. |
| Autorización | RBAC efectivo en Spring Boot, política explícita por método/ruta; denegación por defecto. Laravel verifica acceso y adapta navegación. |
| Cuenta | Estado activo y roles; cuenta inicial interactiva, protección de roles base y del último administrador. |
| Aislamiento | Identidad desde JWT y consultas de recursos propios; no confiar en identificadores de formulario. |
| Sesión web | Cifrada y en archivo; cookie HttpOnly, SameSite, protección CSRF del formulario web. API stateless con Bearer, sin cookies de sesión y CSRF/CORS deshabilitados en su cadena. |
| Datos y operaciones | Validaciones de formulario/DTO/servicio, SQL parametrizado en consultas, transacciones e idempotencia según caso. |
| Exportaciones | Permisos FIN_HISTORIAL/FIN_REPORTES, filtros validados, control de tamaño, generación local, PDF sin recursos remotos/PHP/JS. |
| Auditoría | Acciones administrativas y correcciones financieras según contrato, no auditoría total de tráfico. |

## Configuración efectiva observada (10 de diciembre)

`ENTORNO_LOCAL=SI`, `DEBUG_ACTIVO=NO`, `APP_KEY_CONFIGURADA=SI`, `PERSISTENCIA_SQL_DESHABILITADA=SI`, `SESION_ARCHIVO=SI`, `COOKIE_HTTPONLY=SI`, `COOKIE_SAMESITE_LAX_O_STRICT=SI`, `API_LOOPBACK=SI`. `.env`, `smart-ahorro-api/.env`, `auth-local.env` y `jwt-private.pem` se reportaron ignorados; `auth-test.env` no estaba presente en la ruta inspeccionada. Sin coincidencias de los patrones sensibles revisados; no equivale a una revisión de todos los commits históricos. `COOKIE_SECURE=NO` y `API_HTTPS=NO` corresponden al entorno local HTTP.

Los seis endpoints verificados posteriormente dieron 200 (health) y 401 (cinco rutas privadas sin token). Véase [Pruebas](08-Pruebas.md).

## Requisitos para producción (no validados)

HTTPS extremo público y origen API remoto HTTPS; `APP_DEBUG=false`, `SESSION_SECURE_COOKIE=true`, URL correcta, claves y secretos custodiados y con acceso restringido; usuario MySQL de privilegios mínimos, aislamiento de pruebas, backups cifrados o protegidos, revisión de dependencias y escaneo de secretos/historial antes de publicar. Revisar despliegue, SMTP, límites y supervisión. No exponer los servidores locales a Internet. No afirmar cumplimiento o seguridad total sin auditoría independiente, pruebas de carga y revisión del entorno real.

## Manejo de incidentes

No imprimir claves, tokens ni contraseñas. Al detectar un secreto publicado, revocarlo/rotarlo y evaluar exposición antes de modificar historial Git. Ante error SQL de migración, detener y diagnosticar con respaldo; no ejecutar migraciones destructivas. Para problemas de autorización, comprobar usuario activo, permiso y propiedad; no deshabilitar middleware. Para filtros inválidos corregir entrada, no aceptar discrepancias de respuesta.

Fuentes: `SecurityConfig.java`, `PoliticaRutas.java`, `JwtConfig.java`, `application.properties`, `config/session.php`, `config/database.php`, `.gitignore`, `app/Http/Middleware`, evidencias ROL12-T04.

[Volver al README](../README.md)
