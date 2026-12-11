# Estado del proyecto y cierre ROL12

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Corte del 11 de diciembre de 2026

| Componente | Estado |
| --- | --- |
| Migración modular a Spring Boot | Implementada; Laravel no usa SQL. |
| ROL09 RBAC | Integrado localmente, base real migrada y acceso administrador/financiero confirmado. |
| ROL10 Premium | Implementado; análisis corregido y confirmado; landing mejorado; revisión visual manual aprobada por la usuaria. |
| ROL11 multicriterio y exportación | Implementado, revalidación local y confirmación de usuario; logo y nombre Excel. |
| ROL12 T01 | Diagnóstico Git realizado. |
| ROL12 T03 | Regresión Laravel aprobada, 253/253. |
| ROL12 T04 | Seguridad local revisada en el alcance descrito. |
| ROL12 T05 | Diez documentos aplicados y verificados el 10 de diciembre. |
| ROL12 T06 | Respaldo de código, Git, stash, imágenes, evidencias y MySQL (26 tablas); SHA-256 verificado. Restauración no ensayada. |
| ROL12 T02 | Revisión visual y funcional manual aprobada el 11 de diciembre; sin matriz de dispositivos aportada. |
| ROL12 T07/T08 | Commits, publicación y cierre técnico pendientes. |
| ROL13 | Propuesta descartada por la usuaria sin incorporar cambios; permanece la cancelación de metas. |
| IMP-08 OpenAI | Pospuesto; recomendaciones deterministas operativas. |

## Trazabilidad de Git

Diagnóstico T01: rama `implementacion/rbac-local`, HEAD `7908c03b8bf7f04eb61cf92a6caf25ff5d4f2b99` (merge PR38 con RBAC). 39 archivos con cambios respecto al HEAD y cuatro nuevos no seguidos (43 en total), antes de esta documentación; 1494 inserciones y 613 eliminaciones del diff de los 39 archivos. Sin errores de `git diff --check`; dos stash conservados. `main` local estaba en `1c54778` y `origin/main` en `8ccb0ce` según el diagnóstico; no consultar ni asumir estado remoto actual. No borrar ramas ni stashes, ni usar reset destructivo. ROL10/11 pendientes de commit en ese corte.

## Limitaciones y condiciones de entrega

- El proyecto funciona localmente; no equivale a despliegue listo para producción. HTTP y cookies no Secure se limitan a desarrollo; revisar HTTPS, secretos y configuración productiva.
- Existe un fallo conocido de Vite por ausencia de `resources/css/app.css` en la compilación observada; la interfaz usa activos directos. No se corrigió por alcance. Algunas fuentes de iconos se siguen cargando desde CDN; no garantizar operación offline completa.
- Permisos parciales y formularios administrativos sin lectura pueden reducir flujos accesibles en la interfaz; la autorización de API continúa siendo obligatoria.
- La IA externa está pospuesta; las tablas de IA son preparación del esquema. No afirmar llamadas reales ni consumo presupuestal.
- No hay medición final de latencia, pruebas de carga o auditoría exhaustiva certificadas. La revisión visual y funcional manual fue aprobada; no equivale a certificación de accesibilidad o de compatibilidad con todos los dispositivos. La exportación tiene límites explícitos de tamaño.

## Referencias académicas y trazabilidad

Los requerimientos y reglas aprobados, la arquitectura y adendas del dashboard conservan su autoridad. El README anterior menciona requerimientos v2.1 y adenda v1.3 (6 de diciembre); los documentos oficiales no forman parte de este archivo de código, por lo que no se verifica ni altera aquí la versión definitiva ni se asignan RF nuevos. Antes de entregar, contrastar ROL09–ROL11 con esas referencias y actualizar la matriz de trazabilidad con aprobación del equipo. Esta documentación describe el software; no reemplaza los entregables académicos aprobados.

## Cierre pendiente

La documentación, el respaldo y la revisión visual manual fueron completados. Conservar la copia privada verificada del 10 de diciembre (si se modifican datos después, actualizar el respaldo según necesidad). Organizar cambios por módulo, preservar PR38 y RBAC, revisar diff y secretos, y publicar mediante una rama de integración y PR hacia `main`. Documentar commits, PR y resultados finales cuando existan; no declarar cierre antes de esas comprobaciones.

[Volver al README](../README.md)
