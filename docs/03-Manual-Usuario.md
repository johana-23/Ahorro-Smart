# Manual del usuario financiero

> Smart Ahorro · ADSO SENA · Corte documental: 11 de diciembre de 2026. Estado: validación local aprobada por la usuaria; integración Git y cierre pendientes.

## Acceso y navegación

1. Abrir la página de inicio. Crear una cuenta o iniciar sesión. Si se olvida la contraseña, solicitar recuperación por correo (requiere SMTP operativo).
2. El menú muestra los módulos permitidos. En Mi cuenta se actualiza el nombre y se consulta el correo de solo lectura. El perfil financiero es independiente de la cuenta común.
3. Usar el selector de tema para alternar claro/oscuro; cerrar sesión al terminar, especialmente en equipos compartidos.

## Operaciones financieras

| Módulo | Uso |
| --- | --- |
| Dashboard | Revisar saldo disponible, ingresos/gastos del período, reserva, semáforo, planta y recomendaciones. |
| Perfil / saldo inicial | Registrar perfil y dinero inicial disponible (cero permitido). Ajustar con motivo; el corte original se conserva. |
| Ingresos | Registrar monto, fecha, origen y datos del formulario. Consultar, editar o eliminar según validaciones. |
| Gastos | Registrar monto, fecha, categoría, descripción y tipo fijo/variable. No realizar nuevos gastos elegibles sin fondos disponibles. |
| Metas | Crear objetivo y monto; consultar progreso, editar datos permitidos y cargar imagen si se desea. Cancelar, no eliminar físicamente. |
| Planes | Solicitar propuesta; modificar monto/frecuencia antes de confirmar. Consultar cuotas, pausar/finalizar y conservar versiones. |
| Aportes | Registrar aportes a una meta o cuota, consultar historial, aplicar devoluciones o correcciones auditables según opciones disponibles. |
| Simulación | Comparar alternativas de ahorro sin realizar operaciones reales. |
| Notificaciones | Leer avisos y actualizar preferencias de recordatorios. |
| Análisis | Consultar período, indicadores y recomendaciones basadas en reglas, no en IA generativa. |

El dinero aportado a metas es una transferencia interna, no un gasto. El ahorro inicial de una meta no es un ingreso nuevo. Un ajuste puede revelar saldo negativo: el sistema advierte y restringe nuevas operaciones según sus reglas. Para más información, ver [Arquitectura](01-Arquitectura.md).

## Historial y Reportes multicriterio

Abrir el módulo, definir ambas fechas y desplegar **Filtros avanzados**. Sin fechas explícitas, Historial utiliza el mes actual hasta hoy; Reportes, los seis meses calendario hasta hoy. Seleccionar varios tipos de registro y categorías mediante casillas. Se admiten gastos fijos/variables, origen, metas, estados de metas/planes, búsqueda, monto mínimo y máximo, y orden.

Dentro de cada grupo se combinan alternativas; entre grupos se aplican criterios simultáneos donde correspondan. Categorías y tipo de gasto afectan gastos; origen afecta ingresos; metas/estados afectan aportes y planes. Para excluir otros registros, selecciona expresamente los tipos deseados. Los estados son actuales, no reconstrucciones históricas. Sin selección se incluyen todos los tipos. En planes el monto corresponde a la cuota periódica; en ajustes de saldo se compara la diferencia absoluta.

**Ejemplo:** para consultar gastos de Alimentación o Transporte de al menos $50.000, seleccionar solo Gastos, marcar las dos categorías (si existen en el catálogo), poner monto mínimo 50000 y aplicar fechas. Revisar los totales, que abarcan todo el filtro, no solamente la página. Ordenar el detalle no cambia la cronología de las gráficas. Los indicadores globales siguen identificados por separado; no confundir reserva actual o saldo disponible con el total del período.

## Exportar

Aplicar primero los filtros. Usar los botones PDF o Excel o desplegar **Personalizar exportación**. La sección Consulta siempre se incluye. Seleccionar al menos una sección; los totales corresponden al conjunto filtrado, aunque se elija menos contenido. Historial permite resumen, ingresos, gastos, ahorro, planes y ajustes; Reportes añade categorías, metas/reserva actual y gráfica mensual opcional. El PDF conserva su plantilla institucional; Excel incluye el logo y nombre Smart Ahorro en las hojas, tablas y formatos monetarios. Los límites de seguridad pueden exigir reducir el período o las opciones; no se exporta solamente la página visible.

Los documentos descargados contienen información financiera privada: guardar y compartir de forma responsable.

## Si aparece un error

Revisar fechas, montos y campos requeridos. No reenviar de manera repetida una operación de escritura si no se conoce su resultado; comprobar primero el historial. Si la sesión caducó, iniciar sesión nuevamente. Si la cuenta no dispone de acceso, acudir al administrador. No enviar contraseñas ni capturas con información privada.

Fuentes: `resources/views/`, `routes/web.php`, `app/Support/FiltrosConsultaFinanciera.php`, `ExportacionFinancieraService.php`, `HistorialFinancieroService.java` y `ReporteFinancieroService.java`. Manual sin capturas; la revisión visual y funcional manual fue aprobada por la usuaria el 11 de diciembre de 2026.

[Volver al README](../README.md)
