# Smart Ahorro

Aplicación web responsive de finanzas personales: registro de ingresos y gastos, metas de ahorro, semáforo financiero, planta de ahorro, notificaciones, reportes y recomendaciones.

🔗 **Repositorio:** <https://github.com/johana-23/Ahorro-Smart>

---

## 1. ¿Cómo funciona el proyecto?

Smart Ahorro está formado por **dos aplicaciones que comparten una misma base de datos MySQL**:

```
Navegador ──► Laravel (front, :8000) ──HTTP /api/v1/──► Spring Boot API (:8080) ──► MySQL (smart_ahorro_ia)
                    │                                                                      ▲
                    └──────────────── (modelos Eloquent, lectura/escritura) ───────────────┘
```

| Parte | Carpeta | Tecnología | Responsabilidad |
|---|---|---|---|
| **Front / web** | raíz del proyecto | Laravel 13, PHP 8.3, Blade, Vite + Tailwind 4 | Vistas (landing, login, registro, recuperar contraseña, dashboard), sesión del usuario y servicios de análisis financiero. |
| **API** | `smart-ahorro-api/` | Spring Boot 4, Java 21, Maven | Autenticación (registro, login, refresh, logout, `/me`), JWT firmado con par de claves RSA, recuperación de contraseña por correo, limitación de intentos, y endpoints de dashboard, ingresos, gastos, metas, categorías, historial, notificaciones, perfil y reportes. |

**Flujo de autenticación:** Laravel envía las credenciales a `POST /api/v1/auth/login` de Spring Boot. La API devuelve un JWT de acceso (15 min) y un refresh token; Laravel mantiene la sesión del usuario y el middleware `spring.auth` protege rutas como `/dashboard`. El correo de recuperación apunta a `/reset-password/{token}` en Laravel.

**Estado de la migración:** los módulos antiguos de Laravel (perfil, ingresos, gastos, metas, notificaciones, historial, reportes) están bloqueados por `BlockLegacyModules` mientras se pasan a la API de Spring Boot. Hoy están activos: landing, login, registro, recuperación de contraseña y dashboard.

Rutas principales de la API (`/api/v1`): `GET /health`, `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/forgot-password`, `/auth/reset-password`, `GET /auth/me`.

---

## 2. Requisitos (dependencias)

| Herramienta | Versión | Para qué |
|---|---|---|
| PHP | **8.3 o superior** (con extensión `pdo_mysql`) | Laravel |
| Composer | 2.x | Dependencias PHP |
| Node.js + npm | 20.19+ o 22+ (requerido por Vite 8) | Vite / Tailwind |
| **JDK** | **21** (con `JAVA_HOME` configurado) | Spring Boot |
| Maven | No se instala: se usa el wrapper `mvnw` incluido | Compilar y ejecutar la API |
| **MySQL** | 8.x | Base de datos `smart_ahorro_ia` |
| OpenSSL | cualquiera | Generar las claves JWT |
| Git for Windows (Git Bash) + PowerShell 5.1 | solo si usas `start.bat` | Inicio unificado en Windows |

Paquetes principales: `laravel/framework ^13.8`, `laravel/sanctum`, `barryvdh/laravel-dompdf` (reportes PDF), `laravel/tinker`; Spring Boot starters: web MVC, data-jpa, security, oauth2-resource-server, validation, mail, actuator, y `mysql-connector-j`.

---

## 3. Instalación

### 3.1 Clonar

```bash
git clone <URL-DEL-REPOSITORIO>
cd Ahorro-Smart
```

### 3.2 Base de datos

1. Crea la base de datos:
   ```sql
   CREATE DATABASE smart_ahorro_ia CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
2. Laravel crea parte de las tablas con migraciones (`php artisan migrate`, ver 3.3).
3. Spring Boot trabaja con `ddl-auto=none`: **no crea tablas por sí mismo**. Necesita que existan, entre otras, `users`, `refresh_tokens`, `password_reset_tokens` y `auth_rate_limits`.

> ⚠️ Pendiente para el equipo: el repositorio no incluye un script SQL con las tablas `refresh_tokens` y `auth_rate_limits` ni con las tablas de negocio usadas por la API. Se recomienda agregar un `database/schema.sql` exportado de la base de datos actual (`mysqldump --no-data smart_ahorro_ia > database/schema.sql`) para que cualquier persona pueda levantar el proyecto desde cero.

### 3.3 Laravel (front)

```bash
composer install
cp .env.example .env          # en Windows: copy .env.example .env
php artisan key:generate
php artisan migrate
php artisan db:seed --class=CategoriaSeeder   # categorías por defecto
npm install
npm run build                 # o `npm run dev` para desarrollo
```

Atajo equivalente: `composer run setup`.

Edita `.env` con tus datos:

| Variable | Valor por defecto | Descripción |
|---|---|---|
| `APP_URL` | `http://localhost:8000` | URL del front |
| `DB_CONNECTION` | `mysql` | |
| `DB_HOST` / `DB_PORT` | `127.0.0.1` / `3306` | |
| `DB_DATABASE` | `smart_ahorro_ia` | **Debe ser la misma BD que usa Spring Boot** |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / *(vacío)* | Tus credenciales de MySQL |
| `SMART_AHORRO_API_URL` | `http://127.0.0.1:8080` | Dirección de la API Spring Boot |
| `SESSION_DRIVER`, `CACHE_STORE`, `QUEUE_CONNECTION` | `file`, `file`, `sync` | No requieren servicios extra |
| `MAIL_MAILER` | `log` | Correo de Laravel (no se usa para recuperar contraseña) |

### 3.4 Spring Boot (API)

**a) Generar el par de claves JWT** (fuera del repositorio, nunca se suben):

```bash
mkdir -p ~/.smart-ahorro && cd ~/.smart-ahorro
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt-private.pem
openssl rsa -pubout -in jwt-private.pem -out jwt-public.pem
```

**b) Variables de entorno de la API.** `application.properties` las lee del entorno:

| Variable | Obligatoria | Ejemplo / descripción |
|---|---|---|
| `DB_URL` | No (default `jdbc:mysql://127.0.0.1:3306/smart_ahorro_ia`) | URL JDBC de MySQL |
| `DB_USERNAME` | Sí | Usuario MySQL |
| `DB_PASSWORD` | Sí | Contraseña MySQL |
| `SMART_AHORRO_JWT_PRIVATE_KEY` | Sí | **Ruta** al archivo PEM privado |
| `SMART_AHORRO_JWT_PUBLIC_KEY` | Sí | **Ruta** al archivo PEM público |
| `SMART_AHORRO_WEB_URL` | No (default `http://localhost:8000`) | URL pública de Laravel; se usa en el enlace del correo de recuperación |
| `SMART_AHORRO_MAIL_FROM` | No (default `no-reply@smart-ahorro.local`) | Remitente |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | Para enviar correos | SMTP con STARTTLS obligatorio (puerto 587) |

**c) Arrancar la API:**

```bash
cd smart-ahorro-api
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Verifica en `http://127.0.0.1:8080/api/v1/health` (debe responder `status: UP`).

---

## 4. Ejecutar el proyecto

### Opción A – Manual (cualquier sistema operativo)

Terminal 1 (API): `cd smart-ahorro-api && ./mvnw spring-boot:run`
Terminal 2 (Laravel): `php artisan serve` → abre <http://localhost:8000>
Terminal 3 (opcional, estilos): `npm run dev`

### Opción B – Inicio unificado en Windows

1. Crea el archivo privado `%USERPROFILE%\.smart-ahorro\auth-local.env` (sintaxis Bash) con:
   ```bash
   DB_URL=jdbc:mysql://localhost:3306/smart_ahorro_ia
   DB_USERNAME=root
   DB_PASSWORD=tu_clave
   SMART_AHORRO_JWT_PRIVATE_KEY=C:/Users/tu_usuario/.smart-ahorro/jwt-private.pem
   SMART_AHORRO_JWT_PUBLIC_KEY=C:/Users/tu_usuario/.smart-ahorro/jwt-public.pem
   SMART_AHORRO_WEB_URL=http://localhost:8000
   SPRING_MAIL_HOST=smtp.ejemplo.com
   SPRING_MAIL_PORT=587
   SPRING_MAIL_USERNAME=usuario
   SPRING_MAIL_PASSWORD=clave
   SMART_AHORRO_MAIL_FROM=no-reply@ejemplo.com
   ```
2. Doble clic en **`start.bat`**: verifica JDK 21, claves, conexión a MySQL y puertos libres (8000 y 8080), y levanta ambos servicios.
3. Para detener: **`stop.bat`**.

---

## 5. Pruebas

```bash
php artisan test                      # Laravel (PHPUnit)
cd smart-ahorro-api && ./mvnw test    # Spring Boot (JUnit)
```

Algunas pruebas de la API (p. ej. `DashboardMySqlIntegrationTests`) necesitan MySQL disponible.

---

## 6. Estructura del repositorio

```
├── app/                 Controladores, modelos, middleware y servicios de Laravel
├── resources/views/     Vistas Blade (auth, dashboard, metas, gastos, ...)
├── routes/web.php       Rutas del front
├── database/            Migraciones y seeders de Laravel
├── public/              CSS, JS e imágenes públicas
├── scripts/             Orquestador de inicio/parada (PowerShell + Bash)
├── start.bat / stop.bat Inicio y parada unificados en Windows
└── smart-ahorro-api/    API Spring Boot (controller, service, repository, dto, security)
```

## 7. Seguridad

- Nunca subas `.env`, las claves `.pem` ni `auth-local.env` (ya están fuera del repositorio o en `.gitignore`).
- Las claves JWT y las credenciales se pasan por entorno, no por código.

## 8. Equipo y metodología

Proyecto desarrollado en Bogotá por el equipo de Smart Ahorro, con metodología Scrum.