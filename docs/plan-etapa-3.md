# Plan de la etapa 3: telemetría

Plan aprobado. La parte A cubre la recepción; la parte B, los estados, las consultas y el simulador.

## Parte A: recepción (hecha)

- Mosquitto con usuarios, permisos por tópico y claves desde `.env` (`infra/mosquitto/`).
- Migración V4: `telemetry_events` y `machine_status`.
- Suscriptor MQTT, validación, deduplicación y guardado.
- Tests 1 a 5.

## Parte B: estados, consultas y simulador (pendiente)

- Cálculo del estado operativo y tarea `@Scheduled` de conectividad.
- Endpoints `/api/machines/{id}/telemetry`, `/api/machines/{id}/status` y `/api/fleet/overview`.
- `simulator/` en Python: pide máquinas y lotes a la API y genera recorridos coherentes.
- Escenarios: trabajo normal, transporte, corte de señal con reenvío atrasado, duplicados, mensajes desordenados, temperatura alta y combustible bajo.
- Tests 6 y 7, y la consulta ajena del 5.

## Decisiones

- **Duplicados:** clave única `(device_id, measured_at, sequence_number)` con `ON CONFLICT DO NOTHING`.
- **Sin pérdidas si cae la base:** QoS 1, sesión persistente y confirmación después de guardar. Un mensaje inválido se registra en el log y se descarta.
- **Datos atrasados:** van al historial de la máquina que tenía el dispositivo en ese momento, sin pisar el estado actual.
- **Última comunicación:** corresponde a la máquina que tiene el dispositivo al recibir el mensaje.
- **Reglas de estado:**
  - Detenida: motor apagado.
  - Ralentí: motor encendido, sin movimiento.
  - Trabajando: implemento activo. Si no hay sensor, a velocidad de labor y dentro de un lote, según PostGIS.
  - En transporte: cualquier otro movimiento.
- **Sin comunicación:** a los 30 minutos sin recibir mensajes; 2 minutos en el perfil `demo`.
- **Credenciales MQTT:** el backend solo lee y el simulador solo publica. Una clave por dispositivo queda para cuando haya hardware real.

## Tests

1. Un mensaje publicado en un Mosquitto real se guarda y actualiza la última ubicación.
2. Un mensaje duplicado se guarda una sola vez.
3. Un dato atrasado entra al historial, pero no cambia la ubicación ni el estado actual.
4. Un dato atrasado de un dispositivo reemplazado se atribuye a la máquina anterior.
5. Se descartan mensajes de dispositivos inexistentes, inactivos o de otra organización, y consultar telemetría ajena devuelve 404.
6. Cada combinación de motor, velocidad, implemento y lote da el estado correcto.
7. Superado el umbral, la máquina pasa a `SIN_COMUNICACION` conservando ubicación y estado, y se recupera con el siguiente mensaje.

## Para después

Recorridos en el mapa (etapa 4) y alerta por falta de comunicación (etapa 5).
