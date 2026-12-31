# Agrometry

Plataforma de gestión de flotas y telemetría de maquinaria agrícola para contratistas rurales.

**Estado:** etapa 3 de 6 en curso. Están listos la autenticación, la gestión de la flota y la recepción de telemetría por MQTT. Siguen los estados operativos y el simulador.

## Stack

Java 21, Spring Boot 4, PostgreSQL 17 con PostGIS, Flyway, MQTT con Mosquitto, Testcontainers y GitHub Actions. En las próximas etapas se suman un simulador en Python y el frontend en React.

## Cómo ejecutarlo

Requisitos: Java 21 y Docker. Los comandos son para PowerShell.

1. Crear el archivo de configuración local:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Generar el secreto con el que se firman los tokens:

   ```powershell
   $b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); (Get-Content .env) -replace '^JWT_SECRET=.*', "JWT_SECRET=$([Convert]::ToBase64String($b))" | Set-Content .env -Encoding ascii
   ```

3. Levantar la base de datos (puerto 5433) y el broker MQTT (puerto 1883):

   ```powershell
   docker compose up -d --wait
   ```

4. Iniciar el backend desde la carpeta `backend`:

   ```powershell
   .\mvnw spring-boot:run
   ```

   Para arrancar con datos de ejemplo, usar el perfil `demo`:

   ```powershell
   .\mvnw spring-boot:run "-Dspring-boot.run.profiles=demo"
   ```

   Carga dos establecimientos en Córdoba con sus lotes y tres máquinas con operador y dispositivo. Se ingresa con `demo@agrometry.local` y la clave definida en `DEMO_ADMIN_PASSWORD`. Si los datos ya existen, no los duplica.

La documentación de la API queda en <http://localhost:8080/swagger-ui.html>.

## Tests

Usan una base PostGIS y un broker Mosquitto reales con Testcontainers, así que Docker tiene que estar corriendo. Desde `backend`:

```powershell
.\mvnw clean verify
```

## API

| Método | Endpoint | Acceso |
|---|---|---|
| POST | `/api/auth/register` | Público. Crea la organización y su administrador |
| POST | `/api/auth/login` | Público |
| GET | `/api/auth/me` | Autenticado |
| GET, POST | `/api/users` | Administrador |
| GET, PUT | `/api/users/{id}` | Administrador |
| GET, POST, PUT | `/api/clients` | Consulta: todos. Cambios: administrador y gerente |
| GET, POST, PUT | `/api/establishments` | Igual. Se filtra con `clientId` |
| GET, POST, PUT | `/api/fields` | Igual. Se filtra con `establishmentId`; el límite va en GeoJSON |
| GET, POST, PUT | `/api/machines` | Igual |
| GET, POST, PUT | `/api/operators` | Igual |
| GET, POST, PUT | `/api/devices` | Igual |
| PUT, DELETE | `/api/machines/{id}/operator` | Asignar o retirar operador: administrador y gerente |
| PUT, DELETE | `/api/machines/{id}/device` | Instalar o retirar dispositivo: administrador y gerente |
| GET | `/api/machines/{id}/operator-assignments` | Historial de operadores: todos |
| GET | `/api/machines/{id}/device-installations` | Historial de dispositivos: todos |

## Telemetría

Los dispositivos publican en `org/{organizationId}/devices/{serialNumber}/telemetry` con QoS 1:

```json
{
  "sequenceNumber": 1204,
  "measuredAt": "2026-12-30T14:05:00Z",
  "latitude": -33.0441,
  "longitude": -64.3862,
  "speedKmh": 8.2,
  "headingDeg": 92,
  "engineRpm": 2000,
  "engineTemperatureC": 88,
  "fuelRateLph": 19.5,
  "fuelLevelPct": 64,
  "implementActive": true,
  "extras": { "hydraulicPressureBar": 180 }
}
```

Solo `sequenceNumber` y `measuredAt` son obligatorios, porque no todas las máquinas tienen los mismos sensores. También se aceptan `altitudeM`, `gpsAccuracyM`, `engineLoadPct`, `engineHours`, `oilPressureBar` y `batteryVoltage`. Las variables poco comunes van en `extras`.

El detalle de esta etapa está en [docs/plan-etapa-3.md](docs/plan-etapa-3.md).

## Etapas

1. **Base (lista):** Docker, Flyway, JWT, organizaciones, usuarios y CI.
2. **Flota (lista):** clientes, establecimientos, lotes, máquinas, operadores y dispositivos.
3. **Telemetría:** simulador, MQTT, duplicados, datos atrasados y estados.
4. **Dashboard:** mapa, recorridos y gráficos. Primera versión para mostrar.
5. **Alertas y mantenimiento:** reglas con duración, alertas sin repetir y servicios por horas.
6. **Operaciones y analítica:** órdenes de trabajo, hectáreas, consumo y ralentí.

## Decisiones técnicas

- **Aislamiento entre organizaciones:** el `organizationId` sale siempre del token firmado. Un recurso de otra organización devuelve 404.
- **Aislamiento también en la base:** las claves foráneas incluyen `organization_id`, así que PostgreSQL rechaza relaciones entre organizaciones distintas.
- **Superficie calculada:** las hectáreas de un lote son una columna generada por PostGIS a partir del polígono. No se pueden cargar a mano ni quedar desactualizadas.
- **Asignaciones con historial:** cambiar de operador o dispositivo cierra el registro anterior y abre otro. Un índice único parcial garantiza una sola asignación vigente, incluso con solicitudes simultáneas.
- **Telemetría sin pérdidas ni duplicados:** el backend confirma cada mensaje recién después de guardarlo, y Mosquitto conserva los pendientes si el backend está caído. Los reenvíos se descartan con una clave única.
- **Datos atrasados:** se atribuyen a la máquina que tenía el dispositivo al momento de medir, y no pisan la última ubicación.
- **Permisos en el broker:** no hay acceso anónimo. El backend solo puede leer y el simulador solo puede publicar.
- **Login sin pistas:** un email inexistente y una contraseña incorrecta devuelven el mismo error.
- **Errores uniformes:** toda la API responde con `ProblemDetail`, incluidos los errores de seguridad.
- **Limitación conocida:** los tokens duran una hora y no se revocan. Desactivar a un usuario impide nuevos ingresos, pero su token vigente sirve hasta que expira.
