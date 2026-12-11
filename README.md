# Smart Ahorro

**Aplicación web de planificación y gestión financiera personal**

Proyecto académico del programa Análisis y Desarrollo de Software (ADSO) del SENA. Permite administrar ingresos, gastos, saldo disponible, metas y planes de ahorro, consultar indicadores y recibir recomendaciones deterministas. Incluye administración mediante roles y permisos.

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.


## Funcionalidades

| Área | Alcance actual |
| --- | --- |
| Cuenta | Registro, autenticación, renovación, recuperación por correo, datos personales. |
| Finanzas | Perfil, saldo inicial y ajustes, ingresos y gastos, dashboard, semáforo y planta. |
| Ahorro | Metas, planes, cuotas, aportes, devoluciones, reversiones, simulaciones. |
| Seguimiento | Notificaciones, análisis, historial y reportes multicriterio. |
| Documentos | PDF y XLSX con filtros y secciones seleccionables; identidad institucional, logo y nombre en Excel. |
| Administración | Estadísticas, usuarios, roles, permisos, categorías y auditoría. |
| Presentación | Diseño Premium, SVG de planta, gráficas y modos claro/oscuro. |

## Arquitectura

```mermaid
flowchart LR
    U[Navegador] --> W[Laravel + Blade]
    W -->|HTTP local / HTTPS remoto, JSON, JWT| A[Spring Boot REST]
    A --> D[(MySQL smart_ahorro_ia)]
    W --> S[Sesión cifrada y caché de archivos]
    W --> E[PDF / XLSX]
```

Spring Boot es la autoridad de autenticación, autorización, consultas, reglas y persistencia. Laravel sirve las interfaces y genera documentos a partir de las respuestas autorizadas; no tiene conexión SQL operativa. No se usa Thymeleaf. Los componentes legados no deben reactivarse.

## Inicio rápido (instalación existente)

Con MySQL iniciado, configuración privada y dependencias ya instaladas, desde la raíz en Git Bash:

```bash
./start.bat
```

Abrir <http://localhost:8000>. API: <http://127.0.0.1:8080/api/v1/health>. Para detener: `./stop.bat`. En una instalación nueva, seguir primero [Instalación y ejecución](docs/02-Instalacion.md). No ejecutar migraciones Laravel ni reinstalar el esquema sobre una base con datos.

## Documentación

- [Arquitectura](docs/01-Arquitectura.md)
- [Instalación y ejecución](docs/02-Instalacion.md)
- [Manual del usuario](docs/03-Manual-Usuario.md)
- [Manual del administrador](docs/04-Manual-Administrador.md)
- [Base de datos](docs/05-Base-de-Datos.md)
- [API REST](docs/06-API-REST.md)
- [Seguridad](docs/07-Seguridad.md)
- [Pruebas y evidencias](docs/08-Pruebas.md)
- [Estado y limitaciones](docs/09-Estado-del-Proyecto.md)

## Estado de validación

- ROL09: 903 comprobaciones automatizadas y funcionales del alcance ordinario, previas a ROL10/ROL11 (no representan una suite de la versión final).
- ROL11: instalador de revalidación finalizado correctamente; corrección del encabezado XLSX: 5 pruebas, 94 aserciones.
- ROL12-T03: 253 pruebas Laravel, 2.515 aserciones, sin fallos; T04: configuración local revisada, health 200 y cinco rutas protegidas 401 sin token.
- ROL12-T05/T06: documentación incorporada y respaldo de código, historial, imágenes, evidencias y MySQL (26 tablas) con SHA-256 verificado el 10 de diciembre; restauración no ensayada.
- ROL12-T02: revisión visual y funcional manual aprobada por la usuaria el 11 de diciembre de 2026. No se dispone de una matriz de resoluciones ni de resultados por dispositivo. ROL13 fue descartado sin incorporar cambios: se conserva la cancelación de metas.
- Pendientes: integración Git y cierre. HTTPS y cookies Secure requeridos para producción. OpenAI (IMP-08) permanece pospuesto; las recomendaciones no consumen esa API.

Ver [pruebas y evidencias](docs/08-Pruebas.md) y [estado](docs/09-Estado-del-Proyecto.md). Los conteos corresponden a evidencias comunicadas durante el proyecto; no se suman suites que se solapan.

## Metodología

Trabajo académico colaborativo: análisis, diseño, implementación, pruebas, validación y documentación. La arquitectura y los requerimientos aprobados se conservan; este documento describe el código actual, no los sustituye.

Repositorio: <https://github.com/johana-23/Ahorro-Smart>
