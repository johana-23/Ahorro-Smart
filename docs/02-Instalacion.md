# Instalación, configuración y ejecución

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Requisitos

| Tecnología | Versión / requisito |
| --- | --- |
| PHP | 8.4.1 o superior compatible con `composer.lock`; verificado con 8.5.8. |
| Laravel | 13.24.0 en `composer.lock`. |
| Interfaz | Blade, HTML, CSS y JavaScript; herramientas Vite 8 y Tailwind CSS 4 declaradas, no requeridas para las vistas actuales. |
| Java | JDK 21, con `JAVA_HOME` y `PATH` configurados. |
| Spring Boot | 4.0.10; Spring Web MVC, Security, Validation, Data JPA y JDBC. |
| Maven | Wrapper incluido (`mvnw` y `mvnw.cmd`), distribución 3.10.1. |
| MySQL | 8.0.16 o superior compatible con el esquema consolidado. |
| Composer | 2.x. |
| Node.js y npm | Node 20.19+ o 22.12+ para herramientas JS; verificado con 20.19.0. |
| Exportaciones | DomPDF y ZipArchive (extensión PHP `zip`). |
| Pruebas | JUnit, Spring Boot Test, PHPUnit y `node:test`. |
| Herramientas locales | Git, OpenSSL; Git Bash y PowerShell 5.1 para el lanzador Windows. |

Habilitar las extensiones PHP exigidas por Composer (incluidas DOM, XML, mbstring, fileinfo y OpenSSL), además de `zip` para XLSX. El lanzador Windows requiere `pdo_mysql` exclusivamente para una comprobación de conexión de solo lectura, externa a Laravel. Consultar `composer check-platform-reqs` para comprobar los requisitos instalados.

## Instalación nueva o actualización

No regenerar APP_KEY, claves RSA ni datos en una instalación funcional. Obtener la rama aprobada; los cambios ROL09–ROL11 aún no están publicados al corte. Para una nueva instalación usar el SQL del 9 de diciembre en esquema vacío. Para actualizar una base de 21 tablas utilizar exclusivamente la migración RBAC, con copia verificada y servidores detenidos. Ver [Base de datos](05-Base-de-Datos.md). No ejecutar `php artisan migrate`, `migrate:fresh` ni seeders.

### Preparar Laravel

Desde la raíz, usando Git Bash o una terminal compatible:

```bash
composer install
if [ ! -f .env ]; then
  cp .env.example .env
  php artisan key:generate
fi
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

### Preparar Spring Boot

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

1. Ejecutar [`start.bat`](../start.bat). Comprueba el JDK 21, archivos privados, puertos y conexión MySQL; inicia Spring Boot y Laravel.
2. Abrir <http://localhost:8000>.
3. Para detener los servicios, ejecutar [`stop.bat`](../stop.bat).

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

## Administrador inicial

Solo para una instalación que todavía no tenga administrador: ver [Manual del administrador](04-Manual-Administrador.md). No existe contraseña predeterminada.

## Incidencias conocidas

- `npm run build` no es requisito para arrancar: las vistas usan `public/css` y `public/js` directamente. Se observó un fallo de Vite por ausencia de `resources/css/app.css`; no se corrigió por decisión de alcance. Evitar `composer setup`, que incluye esa compilación y generación de clave. No reinstalar dependencias para resolver problemas de estilo.
- Git Bash en Windows: si existe un alias `winpty php.exe`, usar `command php.exe` en tuberías o redirecciones; para Node aplicar el equivalente si existe un alias. Para refrescar vistas, `command php.exe artisan view:clear` y Ctrl+F5.
- HTTP `000` no es código HTTP: comprobar si los servicios están levantados y el puerto correcto; `401` sin token en rutas privadas es esperado.
- El lanzador exige un entorno privado válido; no mostrar su contenido al solicitar soporte. La instalación local usa HTTP/loopback; para producción revisar [Seguridad](07-Seguridad.md).

Fuentes: `composer.json`, `composer.lock`, `pom.xml`, `.env.example`, `application.properties`, `start.bat`, `stop.bat`, `scripts/start-smart-ahorro.ps1`, `scripts/run-spring-local.sh`.

[Volver al README](../README.md)
