# Plan de la etapa 5: alertas y mantenimiento

Plan aprobado. La parte A cubre las alertas; la parte B, el mantenimiento.

## Parte A: alertas (hecha)

- Migración V6: `alert_rules`, `alert_conditions` y `alerts`.
- Reglas de temperatura de motor, combustible, presión de aceite, batería y falta de comunicación.
- Evaluación con duración mínima, sin alertas repetidas y con cierre automático o manual.
- `GET /api/alerts`, `PATCH /api/alerts/{id}/resolve` y `GET`, `PUT` y `DELETE` en `/api/alert-rules`.
- Página de alertas, contador en el encabezado, avisos en la flota y en el detalle, y edición de reglas.
- Tests 1 a 5 y los casos de alertas del 7.

## Parte B: mantenimiento (hecha)

- Migración V7: `maintenance_plans`, `maintenance_records` y último horómetro en `machine_status`.
- Horas actuales: el mayor entre el valor cargado a mano y el último horómetro recibido.
- Planes por horas, por días o ambos; vence lo que ocurra primero.
- Estado `AL_DIA`, `PROXIMO` o `VENCIDO`, calculado desde el último servicio y no guardado.
- Servicios preventivos y correctivos, con fecha, horas, repuestos, costo y moneda (ARS o USD).
- Tarea `@Scheduled` que alerta por servicio próximo y pasa a crítica al vencer. Registrar el servicio la resuelve.
- `/api/maintenance/plans` y `/api/maintenance/records`.
- Datos de demo: un plan al día, uno próximo y uno vencido.
- Página de mantenimiento e historial en el detalle de la máquina.
- Test 6 y los casos de mantenimiento del 7.

## Decisiones

- **Reglas iniciales en el código:** la base guarda solo los cambios. La regla de una máquina tiene prioridad sobre la de la organización.
- **Umbrales ilustrativos:** los reales dependen del manual de cada máquina.
- **Una alerta activa por máquina y tipo:** lo garantiza un índice único parcial. En mantenimiento será por plan, para que un servicio no oculte a otro.
- **Datos atrasados:** se evalúa solo la medición más nueva y de hasta 5 minutos de antigüedad. Un equipo puede reenviar en orden datos viejos.
- **Duración real:** si pasan más de 2 minutos sin datos, la cuenta vuelve a empezar.
- **Telemetría protegida:** las reglas se evalúan después de guardar, así que una falla en ellas no hace perder la medición.
- **Cierre:** automático cuando el valor es normal durante el mismo tiempo que exige la regla. Tras un cierre manual, si el problema sigue, vuelve a avisar al cumplirse la duración.
- **Motor encendido:** la presión de aceite y la batería no se evalúan con el motor apagado.
- **Permisos:** consultan todos. Administrador, gerente y técnico resuelven alertas y gestionan mantenimiento. Las reglas las editan administrador y gerente.

- **Servicio próximo:** desde el 85 % del intervalo, sea en horas o en días.
- **Avisos de mantenimiento:** suman en el contador de Alertas y no se resuelven a mano, porque volverían a aparecer mientras el servicio siga pendiente.
- **Último servicio:** es el de fecha más nueva, no el último cargado. Entre dos del mismo día vale el último cargado, que permite corregir un error.

## Tests

1. Una condición sostenida crea una alerta; una lectura aislada, no.
2. Si la condición continúa, se actualiza la misma alerta con su valor máximo o mínimo.
3. Los datos atrasados o duplicados no crean ni resuelven alertas.
4. Una máquina sin comunicación genera una sola alerta, que se resuelve cuando vuelve a transmitir.
5. La regla de una máquina tiene prioridad sobre la general, y la presión de aceite se ignora con el motor apagado.
6. Un plan pasa de al día a próximo y vencido por horas o por fecha, y registrar el servicio lo reinicia y resuelve su alerta.
7. Los recursos de otra organización devuelven 404, y un operador que intenta modificarlos en la propia recibe 403.

## Fuera de esta etapa

Códigos de diagnóstico, geocercas, avisos por email o WhatsApp, costo de mantenimiento por hora (etapa 6) y pantallas de alta y edición de la flota.
