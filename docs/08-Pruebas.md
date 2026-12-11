# Pruebas, resultados y evidencias

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Historial de validación comunicada

| Fecha / fase | Alcance | Resultado |
| --- | --- | --- |
| 10 dic / ROL09-T04B | Java, alcance ordinario previo al rediseño final | 359/359, 74 clases; dos clases diagnósticas especiales fuera del alcance ordinario. |
| 10 dic / ROL09-T04C | Laravel previo a ROL10/11 | 248/248; 2452 aserciones. |
| 10 dic / ROL09-T04C | JavaScript | 5/5. |
| 10 dic / ROL09-T04D | Funcionales: web, admin, finanzas, metas, sesiones, concurrencia | 291/291. |
| 10 dic / ROL09 | Total del alcance ordinario de esa versión | 903/903 = 359 + 248 + 5 + 291. No sumar a suites posteriores. |
| 10 dic / ROL11 | Inicial Laravel focalizada | 23 pruebas, 196 aserciones, 1 fallo: simulación HTTP de Historial. |
| 10 dic / ROL11 revalidación | Instalador de corrección y compilación JAR | `ROL11_MULTICRITERIO_VALIDADO_LOCAL`, BUILD SUCCESS. El extracto final no muestra conteo Java/PHPUnit; empaquetado con pruebas omitidas. |
| 10 dic / ROL11 nombre Excel | Presentación XLSX | 5/5, 94 aserciones; confirmación visual del usuario. |
| 10 dic / ROL12-T03 | Suite completa Laravel | 253/253, 2515 aserciones, 55,972 s, sin fallos. |
| 10 dic / ROL12-T04 | Configuración local y HTTP sin token | Diagnóstico sin coincidencias de secretos revisados; 6/6 respuestas esperadas. |
| 10 dic / ROL12-T05/T06 | Documentación y respaldo | 10 documentos aplicados; código, historial, stash, imágenes, evidencias y dump de 26 tablas respaldados; SHA-256 verificado. Sin ensayo de restauración. |
| 11 dic / ROL12-T02 | Revisión manual visual y funcional | Aprobada por la usuaria; sin matriz de dispositivos. ROL13 descartado sin cambios. |

Los resultados son los comunicados por el usuario en la ejecución local y las evidencias previas del proyecto. El archivo fuente adjunto no incluye los logs externos; no se han ejecutado nuevamente en el entorno de documentación. La usuaria confirmó la revisión visual y funcional general el 11 de diciembre de 2026. No se aportó una matriz de resoluciones, capturas ni una suite de navegador exhaustiva; las pruebas de despliegue siguen pendientes.

## Localización de evidencias

Rutas relativas a `$HOME/.smart-ahorro/evidencias/pruebas/` (no publicar logs con datos privados):

| Carpeta | Alcance |
| --- | --- |
| `rol09_t04b3_v2_20261210_014847_6gUpRp` | Java ordinario |
| `rol09_t04c2_v2_20261210_021404_5lYgKp` | Laravel anterior |
| `rol09_t04d4_concurrencia_final_20261210_030951_vwJ7Dx` | Funcionales acumuladas |
| `rol11_20261210_090930_bsC2TU` | Ejecución inicial con fallo |
| `rol11_revalidacion_20261210_093634_EEyNaN` | Revalidación y JAR |
| `rol11_nombre_excel_20261210_095839_LQWzEB` | Presentación Excel |
| `rol12_t03_20261210_153411_DHnsuH` | Regresión Laravel |
| `rol12_t04_20261210_154400_7BR75i` | Diagnóstico configuración; HTTP posterior en terminal |

## Reproducción segura

Laravel: en entorno aislado sin DB de desarrollo, configuración de prueba de `phpunit.xml`, sesión/cache/mail en array, colas sync. Desde la raíz, `command php.exe vendor/bin/phpunit`. Para focalizar: `command php.exe vendor/bin/phpunit --filter 'HistorialIntegrationTest|ReporteIntegrationTest|ExportacionPresentacionTest'`. Antes de ejecutar, confirmar configuración efectiva de prueba y ausencia de caché de configuración de desarrollo. Para Blade usar `command php.exe artisan view:cache` y luego `command php.exe artisan view:clear`. Para JS: `command node.exe --test tests/js/*.test.cjs` (en Git Bash; revisar alias). No reinstalar dependencias por rutina.

Java: compilar desde `smart-ahorro-api/` con `bash ./mvnw -DskipTests test-compile`. Las pruebas de integración requieren `smart_ahorro_ia_rbac_test` con las 26 tablas, usuario restringido a las bases de pruebas, JWT de pruebas y recordatorios deshabilitados. Verificar configuración efectiva y destino antes de ejecutar cualquier suite con MySQL; no cargar `auth-local.env` de desarrollo en esa terminal. Pruebas específicas: `HistorialReportesRestMySqlIntegrationTests`, `ReporteAhorroMySqlIntegrationTests`. Utilizar la configuración de integración privada y el comando ya validado localmente; no se incluye una configuración privada ni se prescribe un comando genérico sin comprobar destino. Las pruebas especiales de administrador inicial y último administrador tienen precondiciones propias; no ejecutar contra datos reales.

## Comprobación HTTP T04

`GET /api/v1/health`: 200; `/historial`, `/historial/exportacion`, `/reportes`, `/reportes/exportacion`, `/admin/usuarios`: 401 sin token. El primer intento dio 000 (sin respuesta); se repitió solo la comprobación HTTP con servidor disponible. Esto prueba rechazo sin token en esas rutas, no todas las autorizaciones posibles.

## Validaciones pendientes

Consolidación Git. No se dispone de evidencia detallada de pruebas por dispositivo, accesibilidad, ensayo de restauración, rendimiento, despliegue HTTPS ni auditoría exhaustiva. No repetir 903 comprobaciones de una versión anterior por simple suma; evaluar regresión según cambios y alcance de entrega.

[Volver al README](../README.md)
