# Modelo de datos e instalación MySQL

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Esquema vigente

MySQL 8.0.16+ compatible, InnoDB y utf8mb4. El archivo `database/sql/Smart_Ahorro_BD_2026-12-09.sql` contiene 26 definiciones de tablas. El SQL anterior del 5 de diciembre (21 tablas) es histórico; no usarlo como instalación final RBAC. Spring Boot usa `ddl-auto=none`; Laravel no tiene conexiones SQL. Los nombres de las tablas de autenticación no implican que Laravel administre esas tablas.

| Área | Tablas |
| --- | --- |
| Identidad y acceso | `users`, `password_reset_tokens`, `refresh_tokens`, `auth_rate_limits`, `rol`, `permiso`, `usuario_rol`, `rol_permiso`, `auditoria_acceso` |
| Finanzas | `perfil`, `saldo_inicial_usuario`, `ajuste_saldo_inicial`, `ingreso`, `gasto`, `categoria`, `solicitud_movimiento` |
| Ahorro | `meta_ahorro`, `plan_ahorro`, `aporte_programado`, `aporte_meta`, `planta_ahorro` |
| Avisos | `notificacion`, `preferencia_recordatorio` |
| Análisis e IA | `analisis_financiero`, `solicitud_ia`, `recomendacion_ia` |

## Relaciones principales

```mermaid
erDiagram
    users ||--o{ usuario_rol : asigna
    rol ||--o{ usuario_rol : integra
    rol ||--o{ rol_permiso : contiene
    permiso ||--o{ rol_permiso : autoriza
    users ||--o{ ingreso : registra
    users ||--o{ gasto : registra
    categoria o|--o{ gasto : clasifica
    users ||--o{ meta_ahorro : posee
    meta_ahorro ||--o{ plan_ahorro : organiza
    plan_ahorro ||--o{ aporte_programado : programa
    meta_ahorro ||--o{ aporte_meta : recibe
    users ||--o| saldo_inicial_usuario : configura
    saldo_inicial_usuario ||--o{ ajuste_saldo_inicial : conserva
```

Diagrama conceptual parcial: el SQL define las claves, restricciones, índices, nulabilidad y políticas de eliminación definitivas. Los aportes pueden referenciar una cuota y un aporte de origen; las correcciones conservan trazabilidad. Los ajustes del saldo preservan el corte inicial y los datos de auditoría. La idempotencia de movimientos se respalda mediante `solicitud_movimiento`. No interpretar las FK con cascada como autorización para eliminar cuentas o metas desde la aplicación.

## Instalación nueva (solo esquema vacío)

1. Con un usuario de instalación autorizado, crear y seleccionar expresamente uno de los esquemas admitidos: `smart_ahorro_ia`, `smart_ahorro_ia_test`, `smart_ahorro_ia_rbac_test` (utf8mb4 / utf8mb4_unicode_ci).
2. En la misma conexión ejecutar `SET @rbac_objetivo = 'nombre_del_esquema';` sustituyendo por el destino real y ejecutar `database/sql/Smart_Ahorro_BD_2026-12-09.sql` con cliente batch sin `--force`.
3. Verificar el marcador de éxito del script, 26 tablas, 23 permisos, 2 roles base (13 y 10 permisos), ocho categorías activas y ausencia de credenciales administrativas precreadas. Configurar usuario de aplicación con privilegios mínimos, sin DDL rutinario. Crear administrador mediante la consola de Spring Boot si no existe.

## Actualización de 21 a 26 tablas

Utilizar exclusivamente `database/sql/Smart_Ahorro_Migracion_RBAC_2026-12-09.sql`, con servicios detenidos, copia SQL verificada, base seleccionada y `@rbac_objetivo` explícito. Confirmar precondiciones del propio script. MySQL realiza commits implícitos del DDL; ante cualquier error no reejecutar automáticamente. El script incorpora RBAC y asigna USUARIO a cuentas existentes, sin crear administrador con contraseña fija.

En el entorno de desarrollo, la migración ya fue ejecutada y validada durante ROL09; no repetir. ROL10/ROL11 no introdujeron nueva migración SQL. La base de pruebas RBAC es `smart_ahorro_ia_rbac_test`, separada de `smart_ahorro_ia`; usar credenciales distintas con privilegios restringidos. Conservar los respaldos fuera de Git, incluidos los archivos privados de imágenes de metas.

Fuentes: los tres SQL de `database/sql/`, `application.properties`, `config/database.php`, repositorios y entidades Java. La presencia de tablas de IA no significa integración activa con OpenAI.

[Volver al README](../README.md)
