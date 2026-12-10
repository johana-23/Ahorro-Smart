# Smart Ahorro

**Aplicación web de planificación y gestión financiera personal**

Proyecto académico del programa Análisis y Desarrollo de Software (ADSO) del SENA, desarrollado con Laravel, Java Spring Boot y MySQL.

Smart Ahorro permite registrar ingresos y gastos, organizar metas y planes de ahorro, controlar el dinero disponible y consultar indicadores que ayudan a tomar decisiones financieras. Incluye recomendaciones basadas en reglas internas y una planta de ahorro que representa la constancia en los aportes.

> **Estado al 7 de diciembre de 2026:** implementación del alcance actual y verificación técnica acumulada completadas (IMP-01 a IMP-07 e IMP-09 a IMP-11). Las pruebas formales y la validación final están pendientes. La integración de OpenAI (IMP-08) está pospuesta; las recomendaciones actuales no utilizan una API de IA.

## Contenido

- [Funcionalidades](#funcionalidades)
- [Arquitectura](#arquitectura)
- [Tecnologías y requisitos](#tecnologías-y-requisitos)
- [Instalación y configuración](#instalación-y-configuración)
- [Ejecución local](#ejecución-local)
- [API REST](#api-rest)
- [Estructura del repositorio](#estructura-del-repositorio)
- [Pruebas y estado técnico](#pruebas-y-estado-técnico)
- [Seguridad](#seguridad)
- [Metodología y documentación](#metodología-y-documentación)

## Funcionalidades

| Módulo | Alcance implementado |
| --- | --- |
| Autenticación | Registro, inicio y cierre de sesión, renovación de tokens y recuperación de contraseña por correo. |
| Perfil | Información personal y financiera; cálculo de capacidad mensual de ahorro. |
| Saldo inicial | Registro del dinero disponible y ajustes auditables, conservando la fecha de corte original. |
| Ingresos y gastos | Registro, consulta, edición y eliminación; clasificación de gastos y validación del saldo cuando corresponde. |
| Metas de ahorro | Creación, edición, imágenes privadas, seguimiento del progreso y cancelación. |
| Planes de ahorro | Propuestas personalizables, frecuencia, calendario de cuotas y conservación de versiones anteriores. |
| Aportes | Registro de aportes libres o asociados a cuotas, devoluciones, reversiones y ajustes auditables. |
| Proyecciones y simulaciones | Comparación de alternativas de ahorro sin registrar movimientos reales. |
| Notificaciones | Avisos de avance, cuotas pendientes y recordatorios configurables. |
| Análisis financiero | Indicadores por período, patrones de consumo, categorías y comparaciones. |
| Historial y reportes | Consultas consolidadas, filtros, totales, información de ahorro y exportación PDF/XLSX. |
| Dashboard | Resumen mensual, saldo disponible, reserva, capacidad de ahorro, semáforo, planta y recomendaciones. |
| Interfaz | Diseño adaptable, modo claro y oscuro, componentes compartidos y páginas de error. |

### Indicadores y reglas de ahorro

- **Saldo disponible:** saldo inicial vigente más los movimientos elegibles posteriores a su fecha de corte, considerando los aportes y devoluciones que afectan el dinero libre. No duplica movimientos anteriores al corte.
- **Resultado del período:** ingresos registrados menos gastos registrados; no representa necesariamente la liquidez actual.
- **Ahorro reservado:** fondos contabilizados en metas, incluidos los fondos retenidos en metas canceladas.
- **Capacidad mensual estimada:** ingresos declarados menos gastos y compromisos declarados en el perfil. Un dato desconocido no equivale a cero.
- Los aportes y devoluciones son transferencias internas, no gastos ni ingresos. Las correcciones conservan el historial; los aportes confirmados no se eliminan físicamente.

**Semáforo financiero.** Compara el ahorro reservado con el promedio de gastos de los tres meses calendario completos anteriores. Verde: cobertura de tres meses o más; amarillo: desde uno y menos de tres; rojo: menos de uno; indeterminado: información insuficiente (por ejemplo, un mes sin gasto positivo registrado).

**Planta de ahorro.** Su estado se calcula en Spring Boot a partir del último aporte nuevo válido a una meta activa. Florece durante las primeras 48 horas, se marchita desde las 48 y antes de las 72 horas, y necesita agua desde las 72 horas. También distingue ausencia de metas activas y ausencia de aportes nuevos. El ahorro inicial no reinicia el contador. El botón «Cuidar planta» dirige a las metas, sin registrar aportes automáticamente.

**Recomendaciones.** El dashboard y el análisis financiero comparten un motor determinista que utiliza indicadores, prioridades, evidencias y advertencias por datos insuficientes. No genera recomendaciones mediante OpenAI ni implica cargos de un proveedor de IA.

Los indicadores utilizan COP y la referencia horaria `America/Bogota`.

## Arquitectura

```mermaid
flowchart LR
    U[Usuario / navegador] -->|HTTP o HTTPS| W[Laravel + Blade]
    W -->|HTTP local o HTTPS remoto / JSON / JWT| A[Spring Boot API REST]
    A -->|JPA / JDBC| D[(MySQL: smart_ahorro_ia)]
    W --> S[Sesión cifrada y caché en archivos]
```

| Capa | Responsabilidades |
| --- | --- |
| Laravel + Blade | Presentación web, validación de formularios, sesión de interfaz, cliente HTTP y generación de PDF/XLSX a partir de los datos de la API. |
| Spring Boot | Autenticación y autorización, reglas de negocio, validaciones definitivas, excepciones, transacciones, consultas y escrituras financieras. |
| MySQL | Persistencia relacional de la aplicación, administrada por Spring Boot. |

Laravel no tiene conexiones SQL operativas. La sesión y la caché se almacenan en archivos; las colas se ejecutan de manera síncrona. El navegador no recibe los tokens JWT de la API: Laravel los mantiene del lado servidor y el middleware `spring.auth` protege las rutas privadas. La API utiliza JWT RS256 con acceso de 15 minutos y renovación revocable.

La migración conserva las vistas Blade originales; no se utiliza Thymeleaf. Los modelos Eloquent, servicios financieros PHP, migraciones y seeders antiguos permanecen como antecedentes y no deben reactivarse. La eliminación física de metas está bloqueada; se utiliza la cancelación.

## Tecnologías y requisitos

| Tecnología | Versión / requisito |
| --- | --- |
| PHP | 8.4.1 o superior compatible con `composer.lock`; verificado con 8.5.8. |
| Laravel | 13.24.0 en `composer.lock`. |
| Interfaz | Blade, HTML, CSS y JavaScript; herramientas Vite 8 y Tailwind CSS 4 disponibles. |
| Java | JDK 21, con `JAVA_HOME` y `PATH` configurados. |
| Spring Boot | 4.0.10; Spring Web MVC, Security, Validation, Data JPA y JDBC. |
| Maven | Wrapper incluido (`mvnw` y `mvnw.cmd`), distribución 3.10.1. |
| MySQL | 8.0.16 o superior compatible con el esquema consolidado. |
| Composer | 2.x. |
| Node.js y npm | Node 20.19+ o 22.12+ compatibles con Vite 8; verificado con 20.19.0. |
| Exportaciones | DomPDF y ZipArchive (extensión PHP `zip`). |
| Pruebas | JUnit, Spring Boot Test, PHPUnit y `node:test`. |
| Herramientas locales | Git, OpenSSL; Git Bash y PowerShell 5.1 para el lanzador Windows. |

Habilitar las extensiones PHP exigidas por Composer (incluidas DOM, XML, mbstring, fileinfo y OpenSSL), además de `zip` para XLSX. El lanzador Windows requiere `pdo_mysql` exclusivamente para una comprobación de conexión de solo lectura, externa a Laravel. Consultar `composer check-platform-reqs` para comprobar los requisitos instalados.

## Instalación y configuración

> Los pasos de instalación corresponden a un entorno nuevo. Si el proyecto ya está configurado, conserva `.env`, `APP_KEY`, las claves JWT, la base instalada y los archivos privados. No vuelvas a ejecutar `key:generate` ni el SQL de instalación sobre datos existentes.

### 1. Obtener el código

```bash
git clone https://github.com/johana-23/Ahorro-Smart.git
cd Ahorro-Smart
```

Usar la rama que contenga la implementación aprobada. Durante la integración local, los cambios pueden no estar todavía publicados en el repositorio remoto.

### 2. Preparar MySQL

**ROL-04 — esquema RBAC (26 tablas).** Esta preparación local no habilita todavía la autorización RBAC en Java. No actualizar las bases existentes ni arrancar la versión estable sobre una base migrada hasta completar y validar el módulo.

- Instalación nueva: [`database/sql/Smart_Ahorro_BD_2026-12-09.sql`](database/sql/Smart_Ahorro_BD_2026-12-09.sql). Crear previamente un esquema vacío con `utf8mb4 / utf8mb4_unicode_ci`, seleccionarlo y establecer `SET @rbac_objetivo = 'nombre_del_esquema';` en la misma conexión. Nombres admitidos: `smart_ahorro_ia`, `smart_ahorro_ia_test`, `smart_ahorro_ia_rbac_test`. Usar el cliente MySQL en modo batch sin `--force`. No utilizar `root` como usuario de la aplicación.
- Actualización de una instalación anterior: [`database/sql/Smart_Ahorro_Migracion_RBAC_2026-12-09.sql`](database/sql/Smart_Ahorro_Migracion_RBAC_2026-12-09.sql). Reservada para el despliegue coordinado tras la validación de RBAC. Requiere copia de seguridad, servicios detenidos y prevalidación del esquema de 21 tablas; seleccionar explícitamente la base y establecer `@rbac_objetivo`. MySQL realiza commits implícitos de DDL: detenerse ante cualquier error, no reejecutar automáticamente.
- El esquema anterior [`Smart_Ahorro_BD_2026-12-05.sql`](database/sql/Smart_Ahorro_BD_2026-12-05.sql) queda como referencia histórica, no como instalación RBAC.
- La base aislada `smart_ahorro_ia_rbac_prevalidacion` conserva la evidencia de migración y no debe conectarse a los servidores. Para pruebas nuevas, usar `smart_ahorro_ia_rbac_test` con una cuenta de aplicación de privilegios limitados. El administrador inicial se creará posteriormente con el procedimiento seguro de Spring Boot; el SQL no crea credenciales administrativas.

Spring Boot utiliza `ddl-auto=none`; no ejecuta cambios automáticos de esquema. Los scripts crean únicamente rutinas auxiliares temporales de instalación o migración que se retiran al finalizar correctamente.

**No ejecutar `php artisan migrate`, `migrate:fresh` ni los seeders de Laravel.** Las tablas financieras y de autenticación pertenecen al backend Java.

### 3. Preparar Laravel

Desde la raíz, usando Git Bash o una terminal compatible:

```bash
composer install
cp .env.example .env  # solo si .env todavía no existe
php artisan key:generate  # solo en una instalación nueva
npm install
npm run build
php artisan config:clear
```

Variables principales del `.env` de Laravel:

```dotenv
APP_NAME="Smart Ahorro"
APP_ENV=local
APP_DEBUG=false
APP_URL=http://localhost:8000
SMART_AHORRO_API_URL=http://127.0.0.1:8080
SESSION_SECURE_COOKIE=false
```

Conservar el `APP_KEY` generado y el resto de opciones de `.env.example`. Las variables `DB_*` no son necesarias en Laravel. No confundir este archivo con la configuración privada de Spring Boot.

### 4. Preparar Spring Boot

Crear un par de claves RSA fuera del repositorio, únicamente si aún no existe:

```bash
mkdir -p "$HOME/.smart-ahorro"
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
  -out "$HOME/.smart-ahorro/jwt-private.pem"
openssl rsa -pubout -in "$HOME/.smart-ahorro/jwt-private.pem" \
  -out "$HOME/.smart-ahorro/jwt-public.pem"
```

Crear el archivo privado `$HOME/.smart-ahorro/auth-local.env` (`%USERPROFILE%\.smart-ahorro\auth-local.env` en Windows). Es un archivo de sintaxis Bash, no el `.env` de Laravel. Ejemplo con valores ficticios para Windows:

```bash
DB_URL='jdbc:mysql://127.0.0.1:3306/smart_ahorro_ia'
DB_USERNAME='usuario_mysql_local'
DB_PASSWORD='REEMPLAZAR_CON_CLAVE_LOCAL'
SMART_AHORRO_JWT_PRIVATE_KEY='C:/Users/TU_USUARIO/.smart-ahorro/jwt-private.pem'
SMART_AHORRO_JWT_PUBLIC_KEY='C:/Users/TU_USUARIO/.smart-ahorro/jwt-public.pem'
SMART_AHORRO_WEB_URL='http://localhost:8000'
SPRING_MAIL_HOST='smtp.example.com'
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME='USUARIO_SMTP'
SPRING_MAIL_PASSWORD='REEMPLAZAR_CON_CLAVE_SMTP'
SMART_AHORRO_MAIL_FROM='no-reply@example.com'
```

Sustituir los valores ficticios por la configuración real sin publicarla. En Linux/macOS utilizar rutas absolutas correspondientes al sistema. Spring Boot lee estas variables del entorno; las claves privadas se especifican mediante rutas a archivos PEM. El correo de recuperación requiere un SMTP configurado con STARTTLS. El lanzador de Windows exige las variables SMTP completas incluso si no se va a probar el correo en ese momento.

La propiedad `SMART_AHORRO_IMAGENES_DIR` permite indicar un directorio privado para las imágenes de metas; por defecto se utiliza `.smart-ahorro/imagenes-metas` dentro del directorio personal. Los recordatorios programados se activan con `SMART_AHORRO_RECORDATORIOS_HABILITADOS=true`; por defecto están desactivados. El lanzador Windows los habilita para el entorno local.

## Ejecución local

### Opción A: inicio unificado en Windows (recomendado)

Con MySQL iniciado, dependencias instaladas, configuración privada preparada y caché de configuración de Laravel limpia:

1. Ejecutar [`start.bat`](start.bat). Comprueba el JDK 21, archivos privados, puertos y conexión MySQL; inicia Spring Boot y Laravel.
2. Abrir <http://localhost:8000>.
3. Para detener los servicios, ejecutar [`stop.bat`](stop.bat).

El lanzador utiliza los puertos locales 8000 y 8080. Si detecta una caché de configuración de Laravel, ejecutar `php artisan config:clear` antes de volver a iniciar. El comprobador PDO del lanzador no realiza escrituras en MySQL ni forma parte de los flujos web.

### Opción B: inicio manual

En una terminal Bash, desde la raíz del repositorio, cargar únicamente el archivo privado de desarrollo conocido:

```bash
set -a
source "$HOME/.smart-ahorro/auth-local.env"
set +a
cd smart-ahorro-api
SERVER_ADDRESS=127.0.0.1 SERVER_PORT=8080 \
SMART_AHORRO_RECORDATORIOS_HABILITADOS=true bash ./mvnw spring-boot:run
```

En otra terminal, desde la raíz del repositorio:

```bash
php artisan serve --host=127.0.0.1 --port=8000
```

| Servicio | Dirección local |
| --- | --- |
| Aplicación web | <http://localhost:8000> |
| Estado de Laravel | <http://127.0.0.1:8000/up> |
| Estado de la API | <http://127.0.0.1:8080/api/v1/health> |

La respuesta `UP` de la API confirma que su endpoint de salud responde, pero no sustituye una prueba de las operaciones financieras ni de la conexión a MySQL. Detener los procesos manuales con Ctrl+C.

## API REST

Prefijo: `/api/v1`. Las rutas protegidas requieren un token de acceso Bearer válido. El backend obtiene la identidad del usuario autenticado y aplica sus reglas de autorización. Las imágenes privadas utilizan solicitudes multipart y respuestas de imagen; las demás operaciones financieras utilizan JSON.

| Recurso | Rutas principales (relativas al prefijo) |
| --- | --- |
| Salud | `GET /health` |
| Autenticación | `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/forgot-password`, `/auth/reset-password`; `GET /auth/me` |
| Dashboard | `GET /dashboard` |
| Perfil | `GET`, `POST /perfil` |
| Saldo inicial | `GET`, `POST /saldo-inicial`; `GET`, `POST /saldo-inicial/ajustes` |
| Ingresos y gastos | `GET`, `POST /ingresos` y `/gastos`; `GET`, `PUT`, `DELETE` sobre `/{id}` de cada recurso |
| Categorías | `GET /categorias` |
| Metas | `GET`, `POST /metas`; `GET`, `PUT /metas/{id}`; `GET`, `POST /metas/{id}/imagen` |
| Planes | `GET`, `POST /metas/{id}/planes`; `POST /metas/{id}/planes/propuesta`; `GET /planes/{id}/aportes-programados`; `POST /planes/{id}/pausa`, `/planes/{id}/finalizacion` |
| Aportes | `GET`, `POST /metas/{id}/aportes`; `POST /metas/{id}/cancelacion`, `/metas/{id}/devoluciones`, `/metas/{id}/ajustes-ahorro-inicial`, `/metas/{id}/aportes/{aporte}/reversion`, `/metas/{id}/aportes/{aporte}/compensacion` |
| Simulación | `GET`, `POST /metas/{id}/simulacion` |
| Notificaciones | `GET /notificaciones`, `/notificaciones/no-leidas`; `POST /notificaciones/{id}/leida`; `GET`, `PUT /notificaciones/preferencias` |
| Análisis | `GET /analisis-financiero` |
| Historial y reportes | `GET /historial`, `/reportes`, `/historial/exportacion`, `/reportes/exportacion` |

Laravel genera los archivos descargables PDF y XLSX con los datos autorizados por la API. El detalle de los contratos, parámetros y validaciones se encuentra en los controladores y DTO de Spring Boot; esta tabla es una referencia de navegación, no una especificación OpenAPI completa.

## Estructura del repositorio

```text
Ahorro-Smart/
├── app/
│   ├── Http/                 # Controladores, middleware y formularios Laravel
│   ├── Providers/            # Configuración de la aplicación
│   ├── Services/Api/         # Clientes HTTP de Spring Boot
│   └── Models/               # Modelos legados, sin uso operativo
├── config/                   # Configuración web y sesiones
├── database/
│   ├── sql/                  # Esquema MySQL consolidado
│   ├── migrations/           # Migraciones legadas (no ejecutar)
│   ├── factories/            # Referencia histórica
│   └── seeders/              # Referencia histórica
├── public/                   # CSS, JavaScript e imágenes públicas
├── resources/views/          # Vistas y componentes Blade
├── routes/web.php            # Rutas web
├── tests/                    # Pruebas PHP y JavaScript
├── scripts/                  # Orquestador PowerShell/Bash
├── start.bat
├── stop.bat
└── smart-ahorro-api/
    ├── pom.xml
    ├── mvnw / mvnw.cmd
    └── src/
        ├── main/java/com/smartahorro/smart_ahorro_api/
        │   ├── controller/   # Endpoints REST
        │   ├── service/      # Reglas de negocio y transacciones
        │   ├── repository/   # Acceso a MySQL
        │   ├── entity/       # Entidades persistentes
        │   ├── dto/          # Contratos de datos
        │   ├── exception/    # Manejo de errores
        │   ├── security/     # Autenticación y autorización
        │   └── config/       # Configuración del backend
        ├── main/resources/   # Propiedades de Spring Boot
        └── test/java/        # Pruebas unitarias e integración
```

## Pruebas y estado técnico

### Comprobaciones ejecutables

Desde la raíz de Laravel:

```bash
php artisan config:clear
php artisan test
node --test tests/js/*.test.cjs
```

Las pruebas Laravel utilizan respuestas simuladas de la API y almacenamiento temporal para sesión y caché. No requieren MySQL. Para compilar el código principal y de pruebas de Java sin ejecutar pruebas:

```bash
cd smart-ahorro-api
bash ./mvnw -DskipTests test-compile
```

### Pruebas de integración de Spring Boot

Usar exclusivamente `smart_ahorro_ia_test`, con el esquema completo, datos de prueba y credenciales de un usuario limitado a esa base. Preparar una copia del SQL consolidado adaptada íntegramente a ese nombre de base antes de instalarla; el original apunta a desarrollo. La configuración privada `smart-ahorro-api/src/main/resources/application-integration.properties` debe apuntar a la base de pruebas y permanecer fuera de Git. Configurar también claves de prueba, deshabilitar los recordatorios programados y comprobar que ninguna variable heredada redirija la conexión a desarrollo.

Solo después de comprobar la conexión efectiva a `smart_ahorro_ia_test` y los permisos del usuario de pruebas, ejecutar desde `smart-ahorro-api/`:

```bash
bash ./mvnw -Dspring.profiles.active=integration test
```

No ejecutar la suite completa con la configuración de desarrollo ni reutilizar la sesión de terminal que cargó `auth-local.env` de desarrollo. Las pruebas pueden insertar, modificar y eliminar datos de prueba.

### Última verificación técnica — 7 de diciembre de 2026

| Comprobación | Resultado |
| --- | --- |
| Compilación Java 21 | BUILD SUCCESS: 155 archivos principales y 59 archivos de pruebas compilados. |
| Sintaxis PHP | 99 archivos sin errores. |
| JavaScript | 6 archivos comprobados. |
| Laravel | 63 rutas web y 65 plantillas Blade verificadas; compilación correcta. |
| Persistencia web | Conexiones SQL deshabilitadas; sesiones cifradas y cookies HttpOnly. |
| Exportaciones | DomPDF y ZipArchive disponibles. |
| SQL | 21 definiciones de tabla en el archivo consolidado. |

Estos son resultados de IMP-11-T08, no conteos de pruebas aprobadas. La verificación no ejecutó pruebas funcionales ni consultó las bases de datos instaladas. Quedan pendientes la ejecución de las suites acumuladas, la validación de seguridad y rendimiento, la apertura real de PDF/XLSX, las pruebas de navegador y la revisión visual de todas las vistas en modo claro y oscuro. Existe una advertencia no bloqueante por uso de API obsoleta en `ImagenMetaService.java`.

## Seguridad

- No publicar `.env`, `auth-local.env`, archivos PEM, configuración privada de integración, contraseñas, tokens o registros con información sensible. Mantener estos archivos fuera del repositorio o ignorados y restringir sus permisos.
- Utilizar un usuario MySQL con privilegios mínimos; separar desarrollo y pruebas. Spring Boot es responsable de la persistencia financiera.
- En despliegues HTTPS: configurar `APP_DEBUG=false`, `SESSION_SECURE_COOKIE=true`, la URL pública correcta y un origen HTTPS para `SMART_AHORRO_API_URL`, sin credenciales, ruta, consulta ni fragmento. HTTP hacia la API solo se admite en loopback.
- Laravel almacena tokens del lado servidor con sesiones cifradas; Spring Boot valida JWT, identidad, propiedad de recursos, datos y reglas de negocio. Las operaciones financieras sensibles utilizan transacciones y mecanismos de idempotencia según su contrato.
- No exponer los servidores locales de desarrollo a Internet. La verificación técnica no equivale a una auditoría completa de seguridad ni a preparación para producción.

## Metodología y documentación

Proyecto desarrollado en equipo mediante Scrum 3, con sprints de dos semana 2. El trabajo sigue las fases de análisis, diseño, implementación, pruebas, validación y documentación.

Las referencias oficiales del proyecto son los requerimientos v2.1 y la adenda del dashboard v1.3 (6 de diciembre de 2026), además de la arquitectura aprobada. La validación de requerimientos y la organización de commits y pull requests se realizarán después de las pruebas acumuladas. La integración de OpenAI permanece fuera del alcance activo hasta nueva aprobación.

Repositorio: <https://github.com/johana-23/Ahorro-Smart>
