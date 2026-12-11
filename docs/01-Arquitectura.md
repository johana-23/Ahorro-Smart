# Arquitectura técnica

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Responsabilidades y flujo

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

## Componentes reales

| Ubicación | Responsabilidad |
| --- | --- |
| `routes/web.php`, `app/Http/Controllers`, `app/Http/Middleware` | Rutas, presentación, autenticación de sesión y comprobación de permisos. |
| `app/Services/Api` | Cliente HTTP y validación del contrato de respuesta. |
| `app/Support/FiltrosConsultaFinanciera.php` | Normaliza filtros, compara respuestas y describe criterios de consulta. |
| `app/Services/ExportacionFinancieraService.php` | Genera PDF (DomPDF) y XLSX (ZipArchive/XML). |
| `resources/views`, `public/css`, `public/js`, `public/img` | Vistas y activos servidos directamente; diseño Premium. |
| `smart-ahorro-api/src/main/java/com/smartahorro/smart_ahorro_api/` | Controladores, DTO, entidades, repositorios, servicios, seguridad y excepciones. |
| `database/sql` | Instalación consolidada y migración RBAC controlada. |

```mermaid
sequenceDiagram
    participant N as Navegador
    participant L as Laravel
    participant S as Spring Boot
    participant M as MySQL
    N->>L: Consulta privada con sesión web
    L->>S: HTTP JSON, Bearer JWT
    S->>M: Verificar identidad y permisos / consulta del usuario
    M-->>S: Datos autorizados
    S-->>L: DTO JSON
    L-->>N: HTML o documento PDF/XLSX
```

Los cambios financieros tienen una única autoridad de escritura. La API valida propiedad del recurso, importe, fecha y reglas de negocio; las operaciones que lo requieren son transaccionales e idempotentes. Para Historial y Reportes, los servicios reutilizan predicados de consulta, y Laravel comprueba la correspondencia de los filtros devueltos antes de renderizar/exportar. La exportación obtiene una nueva consulta; si los datos cambian desde la visualización, puede reflejar el nuevo estado.

## Reglas de indicadores

- **Saldo disponible:** saldo inicial vigente más los movimientos elegibles posteriores a su fecha de corte, considerando los aportes y devoluciones que afectan el dinero libre. No duplica movimientos anteriores al corte.
- **Resultado del período:** ingresos registrados menos gastos registrados; no representa necesariamente la liquidez actual.
- **Ahorro reservado:** fondos contabilizados en metas, incluidos los fondos retenidos en metas canceladas.
- **Capacidad mensual estimada:** ingresos declarados menos gastos y compromisos declarados en el perfil. Un dato desconocido no equivale a cero.
- Los aportes y devoluciones son transferencias internas, no gastos ni ingresos. Las correcciones conservan el historial; los aportes confirmados no se eliminan físicamente.

**Semáforo financiero.** Compara el ahorro reservado con el promedio de gastos de los tres meses calendario completos anteriores. Verde: cobertura de tres meses o más; amarillo: desde uno y menos de tres; rojo: menos de uno; indeterminado: información insuficiente (por ejemplo, un mes sin gasto positivo registrado).

**Planta de ahorro.** Su estado se calcula en Spring Boot a partir del último aporte nuevo válido a una meta activa. Florece durante las primeras 48 horas, se marchita desde las 48 y antes de las 72 horas, y necesita agua desde las 72 horas. También distingue ausencia de metas activas y ausencia de aportes nuevos. El ahorro inicial no reinicia el contador. El botón «Cuidar planta» dirige a las metas, sin registrar aportes automáticamente.

**Recomendaciones.** El dashboard y el análisis financiero comparten un motor determinista que utiliza indicadores, prioridades, evidencias y advertencias por datos insuficientes. No genera recomendaciones mediante OpenAI ni implica cargos de un proveedor de IA.

Los indicadores utilizan COP y la referencia horaria `America/Bogota`.

## Interfaz y alcance

`theme.css`, `layout.css` y `landing-premium.css` contienen el sistema visual; las cinco imágenes SVG de la planta están en `public/img/planta`. Las vistas cargan activos mediante `asset()`. El layout mantiene referencias externas a Font Awesome y Bootstrap Icons: no debe afirmarse que todos los recursos son completamente locales. La plantilla PDF tiene estilos independientes. La usuaria aprobó la revisión visual y funcional manual el 11 de diciembre; no se dispone de una matriz de pruebas por resolución y modo de color.

Fuentes: `config/database.php`, `config/session.php`, `routes/web.php`, `resources/views/layouts/app.blade.php`, `SecurityConfig.java`, `application.properties`, `HistorialFinancieroService.java`, `ReporteFinancieroService.java`.

[Volver al README](../README.md)
