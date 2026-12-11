# Referencia de la API REST

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Convenciones

Base local `http://127.0.0.1:8080/api/v1`. HTTP local / HTTPS remoto, JSON, autenticación `Authorization: Bearer <token>`. No incluir tokens reales en ejemplos. Los parámetros se validan antes de invocar servicios. El usuario se obtiene del JWT, no de un identificador de usuario enviado para suplantación. Las imágenes de metas usan multipart o una respuesta de imagen. Las rutas de exportación de la API devuelven JSON; Laravel crea PDF/XLSX.

| Método | Ruta relativa | Acceso |
| --- | --- | --- |
| GET | `/health` | Público |
| POST | `/auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/forgot-password`, `/auth/reset-password` | Regla pública de la cadena; cada operación valida sus datos o token según contrato |
| GET | `/auth/me`, `/cuenta/perfil` | Autenticado |
| PATCH | `/cuenta/perfil` | Autenticado |

### Inventario de rutas protegidas

Extraído de `PoliticaRutas.java`, no de una especificación inventada. Las reglas internas y la propiedad de los recursos siguen aplicando.

| Método | Ruta relativa | Permiso |
| --- | --- | --- |
| GET | `/dashboard` | `FIN_DASHBOARD` |
| GET | `/perfil` | `FIN_PERFIL` |
| POST | `/perfil` | `FIN_PERFIL` |
| GET | `/saldo-inicial` | `FIN_SALDO` |
| GET | `/saldo-inicial/ajustes` | `FIN_SALDO` |
| POST | `/saldo-inicial` | `FIN_SALDO` |
| POST | `/saldo-inicial/ajustes` | `FIN_SALDO` |
| GET | `/ingresos` | `FIN_INGRESOS` |
| GET | `/ingresos/{id}` | `FIN_INGRESOS` |
| POST | `/ingresos` | `FIN_INGRESOS` |
| PUT | `/ingresos/{id}` | `FIN_INGRESOS` |
| DELETE | `/ingresos/{id}` | `FIN_INGRESOS` |
| GET | `/gastos` | `FIN_GASTOS` |
| GET | `/gastos/{id}` | `FIN_GASTOS` |
| GET | `/categorias` | `FIN_GASTOS` |
| POST | `/gastos` | `FIN_GASTOS` |
| PUT | `/gastos/{id}` | `FIN_GASTOS` |
| DELETE | `/gastos/{id}` | `FIN_GASTOS` |
| GET | `/metas` | `FIN_METAS` |
| GET | `/metas/{id}` | `FIN_METAS` |
| GET | `/metas/{id}/imagen` | `FIN_METAS` |
| POST | `/metas` | `FIN_METAS` |
| POST | `/metas/{id}/imagen` | `FIN_METAS` |
| PUT | `/metas/{id}` | `FIN_METAS` |
| GET | `/metas/{id}/planes` | `FIN_PLANES` |
| GET | `/planes/{id}/aportes-programados` | `FIN_PLANES` |
| POST | `/metas/{id}/planes` | `FIN_PLANES` |
| POST | `/metas/{id}/planes/propuesta` | `FIN_PLANES` |
| POST | `/planes/{id}/pausa` | `FIN_PLANES` |
| POST | `/planes/{id}/finalizacion` | `FIN_PLANES` |
| GET | `/metas/{id}/aportes` | `FIN_APORTES` |
| POST | `/metas/{id}/aportes` | `FIN_APORTES` |
| POST | `/metas/{id}/cancelacion` | `FIN_APORTES` |
| POST | `/metas/{id}/devoluciones` | `FIN_APORTES` |
| POST | `/metas/{id}/aportes/{aporte}/reversion` | `FIN_APORTES` |
| POST | `/metas/{id}/aportes/{aporte}/compensacion` | `FIN_APORTES` |
| POST | `/metas/{id}/ajustes-ahorro-inicial` | `FIN_APORTES` |
| GET | `/metas/{id}/simulacion` | `FIN_SIMULACIONES` |
| POST | `/metas/{id}/simulacion` | `FIN_SIMULACIONES` |
| GET | `/notificaciones` | `FIN_NOTIFICACIONES` |
| GET | `/notificaciones/no-leidas` | `FIN_NOTIFICACIONES` |
| GET | `/notificaciones/preferencias` | `FIN_NOTIFICACIONES` |
| POST | `/notificaciones/{id}/leida` | `FIN_NOTIFICACIONES` |
| PUT | `/notificaciones/preferencias` | `FIN_NOTIFICACIONES` |
| GET | `/analisis-financiero` | `FIN_ANALISIS` |
| GET | `/historial` | `FIN_HISTORIAL` |
| GET | `/historial/exportacion` | `FIN_HISTORIAL` |
| GET | `/reportes` | `FIN_REPORTES` |
| GET | `/reportes/exportacion` | `FIN_REPORTES` |
| GET | `/admin/usuarios` | `ADM_USUARIOS_LEER` |
| GET | `/admin/usuarios/{id}` | `ADM_USUARIOS_LEER` |
| PATCH | `/admin/usuarios/{id}/estado` | `ADM_USUARIOS_ESTADO` |
| GET | `/admin/roles` | `ADM_ROLES_LEER` |
| GET | `/admin/roles/{id}` | `ADM_ROLES_LEER` |
| POST | `/admin/roles` | `ADM_ROLES_GESTIONAR` |
| PATCH | `/admin/roles/{id}` | `ADM_ROLES_GESTIONAR` |
| GET | `/admin/permisos` | `ADM_PERMISOS_LEER` |
| PUT | `/admin/roles/{id}/permisos` | `ADM_PERMISOS_GESTIONAR` |
| PUT | `/admin/usuarios/{id}/roles` | `ADM_ASIGNAR_ROLES` |
| GET | `/admin/auditoria` | `ADM_AUDITORIA` |
| GET | `/admin/categorias` | `ADM_CATEGORIAS` |
| POST | `/admin/categorias` | `ADM_CATEGORIAS` |
| PATCH | `/admin/categorias/{id}` | `ADM_CATEGORIAS` |
| GET | `/admin/estadisticas` | `ADM_ESTADISTICAS` |

## Consultas multicriterio (Historial y Reportes)

| Parámetro | Contrato |
| --- | --- |
| `inicio`, `fin` | Ambos o ninguno; AAAA-MM-DD, orden válido, sin fechas futuras. |
| `tipos` | Lista CSV de tipos de registro, ver valores abajo. |
| `categorias`, `metas` | CSV de identificadores positivos. |
| `incluirSinClasificar` | `true` o `false`. |
| `tiposGasto` | `fijo`, `variable` (CSV). |
| `estadosMeta` | `en_progreso`, `cumplida`, `cancelada` (CSV). |
| `estadosPlan` | `activo`, `pausado`, `finalizado`, `cumplido` (CSV). |
| `origen`, `buscar` | Texto no vacío; máximo 100 y 200 caracteres respectivamente. |
| `montoMin`, `montoMax` | Decimal no negativo, máximo 9999999999.99, hasta 2 decimales; min <= max. |
| `orden` | `recientes` (por defecto), `antiguos`, `monto_mayor`, `monto_menor`. |
| `pagina`, `tamano` | Solo Historial no exportación; enteros positivos, máximo 50 registros por página. |
| `tipo`, `categoriaId`, `sinClasificar` | Contrato anterior, compatible sin mezclar con su equivalente múltiple; categoría anterior solo gastos. |

Tipos de `FiltroHistorial.Tipo`: `INGRESO`, `GASTO`, `NORMAL`, `DEVOLUCION`, `REVERSION_APORTE`, `COMPENSACION_DEVOLUCION`, `SALDO_INICIAL`, `AJUSTE_INICIAL_AUMENTO`, `AJUSTE_INICIAL_DISMINUCION`, `VERSION_PLAN`, `SALDO_INICIAL_DISPONIBLE`, `AJUSTE_SALDO_INICIAL`.

Cada parámetro se transmite una sola vez (listas separadas por coma, no repetición de claves); máximo 50 elementos distintos por lista y 1000 caracteres CSV. Categorías hasta 4294967295; las metas son enteros positivos representables como long. Se rechazan claves desconocidas, listas duplicadas, importes inválidos y combinaciones incompatibles. Laravel transforma las casillas `[]` del formulario a este formato. Los parámetros `personalizar` y `secciones[]` pertenecen a la descarga web, no a Spring Boot.

Ejemplo ilustrativo (identificadores ficticios): `GET /historial?inicio=2026-12-01&fin=2026-12-10&tipos=GASTO&categorias=1,2&montoMin=50000&orden=monto_mayor`. Usar los IDs reales del catálogo autorizado. La respuesta contiene filtros efectivos y opciones de categorías/metas. Los totales se calculan sobre todo el conjunto; el historial paginado es solo una parte.

Historial exporta hasta 500 registros; Reportes admite hasta 120 meses calendario. Laravel aplica además máximo 3000 filas totales de documento y 4000 caracteres por texto. Si se excede un límite, reducir filtros/período. Los documentos se generan desde `/historial/exportar/{formato}` y `/reportes/exportar/{formato}`, con `pdf` o `xlsx`.

## Respuestas y errores

Éxitos según operación: 200, 201 o 204. Fallos según contrato: 400 datos inválidos; 401 autenticación; 403 permiso; 404 recurso no accesible; 409 conflicto de negocio; 429 límite; 503 autorización o servicio no disponible. Laravel puede devolver 502 si la respuesta API es incompatible, como filtros devueltos distintos de los solicitados. `ApiErrorResponse` contiene `status`, `error`, `message`, `path`; consultar DTO específicos para contratos de cuerpo. No es OpenAPI exhaustivo: fuentes `controller/`, `dto/`, `exception/`, `security/PoliticaRutas.java`, `SecurityConfig.java`, `ParametrosConsultaFinanciera.java` y `routes/web.php`.

[Volver al README](../README.md)
