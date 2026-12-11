# Manual de administración y roles

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Ingreso

Usar el inicio de sesión habitual con una cuenta activa que tenga permisos administrativos. El menú se adapta a los permisos efectivos; la cuenta ADMINISTRADOR base no obtiene permisos financieros automáticamente. No existe usuario o contraseña universal. La cuenta inicial de desarrollo ya fue creada y su acceso fue confirmado el 10 de diciembre de 2026.

### Creación inicial (solo una instalación nueva sin administrador)

Detener los servicios. Desde la raíz, en Git Bash, cargar únicamente el archivo privado de desarrollo y compilar el JAR si aún no existe. Verificar la base de destino y que no exista una asignación ADMINISTRADOR antes de proceder. El comando limita el destino a loopback y a `smart_ahorro_ia` o `smart_ahorro_ia_rbac_test`. Para desarrollo:

```bash
set -a
source "$HOME/.smart-ahorro/auth-local.env"
set +a
(cd smart-ahorro-api && bash ./mvnw -DskipTests package)
winpty java.exe -jar smart-ahorro-api/target/smart-ahorro-api-0.0.1-SNAPSHOT.jar --crear-administrador smart_ahorro_ia
```

En una consola con lectura oculta (PowerShell/CMD o winpty en Git Bash), confirmar `CREAR smart_ahorro_ia`, introducir nombre, correo nuevo y contraseña de 12 a 72 caracteres y máximo 72 bytes UTF-8, y repetirla. No pasar contraseñas por argumentos. El comando rechaza un segundo bootstrap o un correo existente; no eleva usuarios existentes. No repetirlo sobre la instalación actual.

## Operación administrativa

| Pantalla | Acciones |
| --- | --- |
| Panel administrativo | Consultar estadísticas de cuentas y roles. |
| Usuarios | Buscar y consultar cuentas, cambiar estado activo/inactivo, asignar roles si se tienen permisos. |
| Roles | Consultar, crear y editar roles personalizados; conservar roles base protegidos. |
| Permisos | Consultar el catálogo, configurar permisos de roles autorizados. |
| Categorías | Consultar, crear y modificar catálogo, incluido su estado. |
| Auditoría | Consultar eventos administrativos y su contexto; no editar historial. |
| Mi cuenta | Actualizar nombre; correo de solo lectura. |

Las acciones requieren los permisos correspondientes; Spring Boot es la autoridad. No se otorgan permisos mediante manipulación de sesión o datos desde Laravel. La protección del último administrador evita dejar la plataforma sin acceso administrativo. Las cuentas con permisos parciales por identificador pueden tener menos opciones de formulario si no cuentan también con permisos de lectura; esta limitación del flujo de interfaz fue documentada en ROL08. No interpretar la ausencia de un botón como único control de seguridad.

## Catálogo de permisos inicial (23)

| Código | Nombre SQL | Rol base |
| --- | --- | --- |
| `FIN_DASHBOARD` | Dashboard financiero | USUARIO |
| `FIN_PERFIL` | Perfil financiero | USUARIO |
| `FIN_SALDO` | Saldo inicial | USUARIO |
| `FIN_INGRESOS` | Ingresos | USUARIO |
| `FIN_GASTOS` | Gastos | USUARIO |
| `FIN_METAS` | Metas | USUARIO |
| `FIN_PLANES` | Planes de ahorro | USUARIO |
| `FIN_APORTES` | Aportes | USUARIO |
| `FIN_SIMULACIONES` | Simulaciones | USUARIO |
| `FIN_NOTIFICACIONES` | Notificaciones | USUARIO |
| `FIN_ANALISIS` | Analisis financiero | USUARIO |
| `FIN_HISTORIAL` | Historial | USUARIO |
| `FIN_REPORTES` | Reportes | USUARIO |
| `ADM_ESTADISTICAS` | Estadisticas administrativas | ADMINISTRADOR |
| `ADM_USUARIOS_LEER` | Consultar usuarios | ADMINISTRADOR |
| `ADM_USUARIOS_ESTADO` | Estado de cuentas | ADMINISTRADOR |
| `ADM_ROLES_LEER` | Consultar roles | ADMINISTRADOR |
| `ADM_ROLES_GESTIONAR` | Gestionar roles | ADMINISTRADOR |
| `ADM_PERMISOS_LEER` | Consultar permisos | ADMINISTRADOR |
| `ADM_PERMISOS_GESTIONAR` | Configurar permisos | ADMINISTRADOR |
| `ADM_ASIGNAR_ROLES` | Asignar roles | ADMINISTRADOR |
| `ADM_CATEGORIAS` | Gestionar categorias | ADMINISTRADOR |
| `ADM_AUDITORIA` | Consultar auditoria | ADMINISTRADOR |

Un rol personalizado permite combinar permisos. Los roles base son protegidos. La auditoría registra acciones administrativas exitosas con actor (o sistema), objetivo, antes/después, motivo y fecha; no es un registro exhaustivo de todos los intentos HTTP.

Fuentes: `AdministradorInicialComando.java`, `AdministradorInicialService.java`, `PoliticaRutas.java`, `Admin*Controller.java`, `Admin*Service.java`, `resources/views/admin/`, SQL consolidado del 9 de diciembre.

[Volver al README](../README.md)
