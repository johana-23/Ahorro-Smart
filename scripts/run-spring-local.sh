#!/usr/bin/env bash
# Run only through Git for Windows Bash. Never print the private file.
set +x
set -e
fail() { printf '[ERROR] %s\n' "$1" >&2; exit 1; }
command -v cygpath >/dev/null || fail 'Se necesita Git Bash de Windows.'
# Use the same private file as the manual Git Bash startup.
private_file="${SMART_AHORRO_ENV_FILE:-$HOME/.smart-ahorro/auth-local.env}"
private_file="$(cygpath -u "$private_file")"
if [[ ! -f "$private_file" && -z "${SMART_AHORRO_ENV_FILE:-}" && -n "${USERPROFILE:-}" ]]; then
    private_file="$(cygpath -u "$USERPROFILE")/.smart-ahorro/auth-local.env"
    export HOME="$(cygpath -u "$USERPROFILE")"
fi
[[ -r "$private_file" ]] || fail 'No se encuentra auth-local.env en la carpeta privada del usuario.'
# Do not accidentally accept credentials inherited from a different launch.
required=(DB_URL DB_USERNAME DB_PASSWORD SMART_AHORRO_JWT_PRIVATE_KEY SMART_AHORRO_JWT_PUBLIC_KEY SMART_AHORRO_WEB_URL SPRING_MAIL_HOST SPRING_MAIL_PORT SPRING_MAIL_USERNAME SPRING_MAIL_PASSWORD SMART_AHORRO_MAIL_FROM)
for name in "${required[@]}"; do unset "$name"; done
# This is a trusted local Bash file, not a dotenv file or untrusted input.
set -a
if ! source "$private_file" >/dev/null 2>&1; then
    fail 'No se pudo cargar auth-local.env. Revisa su sintaxis en Git Bash.'
fi
set +a
set +x
set -e
for name in "${required[@]}"; do
    [[ -n "${!name:-}" ]] || fail "Falta la variable $name en auth-local.env."
    export "$name"
done
# Explicit development scope: local MySQL and the approved schema.
if [[ "$DB_URL" =~ ^jdbc:mysql://(localhost|127\.0\.0\.1):([0-9]{1,5})/smart_ahorro_ia$ ]]; then
    export SA_DB_HOST="${BASH_REMATCH[1]}"
    export SA_DB_PORT="${BASH_REMATCH[2]}"
else
    fail 'DB_URL debe usar jdbc:mysql://localhost:3306/smart_ahorro_ia (o 127.0.0.1 y el puerto local correspondiente).'
fi
(( 10#$SA_DB_PORT >= 1 && 10#$SA_DB_PORT <= 65535 )) || fail 'Puerto MySQL invalido.'
[[ "$SMART_AHORRO_WEB_URL" == 'http://localhost:8000' || "$SMART_AHORRO_WEB_URL" == 'http://127.0.0.1:8000' ]] || fail 'SMART_AHORRO_WEB_URL debe apuntar al puerto 8000 local.'
for name in SMART_AHORRO_JWT_PRIVATE_KEY SMART_AHORRO_JWT_PUBLIC_KEY; do
    path="$(cygpath -u "${!name}")"
    [[ -f "$path" && -r "$path" && -s "$path" ]] || fail "Archivo PEM no legible: $name."
    printf -v "$name" '%s' "$(cygpath -w "$path")"
    export "$name"
done
# Keep incompatible inherited options out of Java 21 and Maven.
unset JDK_JAVA_OPTIONS JAVA_TOOL_OPTIONS _JAVA_OPTIONS MAVEN_OPTS MAVEN_ARGS BASH_ENV
unset SPRING_APPLICATION_JSON SPRING_CONFIG_LOCATION SPRING_CONFIG_ADDITIONAL_LOCATION SPRING_CONFIG_NAME SPRING_CONFIG_IMPORT SPRING_PROFILES_INCLUDE
if [[ -n "${JAVA_HOME:-}" ]]; then
    java_home="$(cygpath -u "$JAVA_HOME")"
else
    javac_path="$(command -v javac || true)"
    [[ -n "$javac_path" ]] || fail 'Configura JAVA_HOME con el JDK 21 en Windows.'
    java_home="$(cd "$(dirname "$javac_path")/.." && pwd)"
fi
[[ -x "$java_home/bin/java.exe" && -x "$java_home/bin/javac.exe" ]] || fail 'JAVA_HOME no apunta a un JDK valido.'
version="$("$java_home/bin/java.exe" -version 2>&1)" || fail 'No se pudo ejecutar Java.'
[[ "$version" =~ version\ \"21([.\"+-]) ]] || fail 'El proyecto requiere JDK 21. Revisa JAVA_HOME.'
export JAVA_HOME="$(cygpath -w "$java_home")"
export PATH="$java_home/bin:$PATH"
export SPRING_PROFILES_ACTIVE=default
export SPRING_DATASOURCE_URL="$DB_URL"
export SPRING_DATASOURCE_USERNAME="$DB_USERNAME"
export SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD"
export SPRING_JPA_HIBERNATE_DDL_AUTO=none
# Habilitar avisos solo en el proceso local de la aplicación, no en la terminal de pruebas.
export SMART_AHORRO_RECORDATORIOS_HABILITADOS=true
export SERVER_ADDRESS=127.0.0.1 SERVER_PORT=8080
# Do not let MSYS rewrite JDBC strings, passwords, or already-native PEM paths.
export MSYS2_ENV_CONV_EXCL="DB_URL;DB_USERNAME;DB_PASSWORD;SPRING_DATASOURCE_URL;SPRING_DATASOURCE_USERNAME;SPRING_DATASOURCE_PASSWORD;SMART_AHORRO_JWT_PRIVATE_KEY;SMART_AHORRO_JWT_PUBLIC_KEY;SMART_AHORRO_WEB_URL;SPRING_MAIL_USERNAME;SPRING_MAIL_PASSWORD;SMART_AHORRO_MAIL_FROM"
printf '[OK] Variables privadas, claves JWT y JDK 21 verificados.\n'
# Verify real DB credentials and schema via the existing PHP PDO driver.
# The query is read-only; failures are deliberately reported without secrets.
php_bin="$(cygpath -u "$SA_PHP_BIN")"
MSYS2_ARG_CONV_EXCL='*' "$php_bin" -r '
try {
    $pdo = new PDO("mysql:host=".getenv("SA_DB_HOST").";port=".getenv("SA_DB_PORT").";dbname=smart_ahorro_ia;charset=utf8mb4", getenv("DB_USERNAME"), getenv("DB_PASSWORD"), [PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION, PDO::ATTR_TIMEOUT=>5]);
    if ($pdo->query("SELECT DATABASE()")->fetchColumn() !== "smart_ahorro_ia") { exit(1); }
    foreach (["users","refresh_tokens","password_reset_tokens","auth_rate_limits"] as $table) { $pdo->query("SELECT 1 FROM `".$table."` LIMIT 1"); }
} catch (Throwable $e) { exit(1); }
' || fail 'No se pudo consultar smart_ahorro_ia. Revisa MySQL Server, credenciales, tablas Auth y extension pdo_mysql de PHP.'
printf '[OK] Conexion y tablas Auth de smart_ahorro_ia verificadas (solo lectura).\n'
unset SA_DB_HOST SA_DB_PORT SA_PHP_BIN
[[ -f ./mvnw ]] || fail 'No se encuentra el Maven Wrapper.'
printf '[INFO] Iniciando Spring Boot con el perfil default.\n'
exec bash ./mvnw spring-boot:run
