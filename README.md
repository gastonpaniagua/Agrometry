# Agrometry

[![Backend CI](https://github.com/gastonpaniagua/Agrometry/actions/workflows/backend-ci.yml/badge.svg?branch=main)](https://github.com/gastonpaniagua/Agrometry/actions/workflows/backend-ci.yml)
[![Frontend CI](https://github.com/gastonpaniagua/Agrometry/actions/workflows/frontend-ci.yml/badge.svg?branch=main)](https://github.com/gastonpaniagua/Agrometry/actions/workflows/frontend-ci.yml)
[![Simulator CI](https://github.com/gastonpaniagua/Agrometry/actions/workflows/simulator-ci.yml/badge.svg?branch=main)](https://github.com/gastonpaniagua/Agrometry/actions/workflows/simulator-ci.yml)
[![Docker CI](https://github.com/gastonpaniagua/Agrometry/actions/workflows/docker-ci.yml/badge.svg?branch=main)](https://github.com/gastonpaniagua/Agrometry/actions/workflows/docker-ci.yml)

Plataforma de gestión de flotas y telemetría de maquinaria agrícola para contratistas rurales.

![Mapa en vivo con la cosechadora y la pulverizadora en Campo Norte](docs/img/mapa-en-vivo.gif)

*Mapa en vivo, acelerado 50 veces. Los datos son del simulador.*

| Órdenes de trabajo | Uso de la flota |
|---|---|
| ![Órdenes en curso con el avance estimado de cada lote](docs/img/ordenes.png) | ![Horas con motor encendido, consumo y superficie por máquina](docs/img/reportes.png) |

**Estado:** las 6 etapas están terminadas. Están listos la autenticación, la gestión de la flota, la telemetría por MQTT con estados operativos, el simulador y el dashboard con mapa en vivo, recorridos y gráficos. También las alertas, el mantenimiento preventivo, las órdenes de trabajo y los reportes de uso. El proyecto partió de una [investigación y propuesta funcional](docs/propuesta-funcional.md).

## Lo más destacado

- **Aislamiento entre organizaciones en dos capas:** la API filtra por la organización del token y PostgreSQL rechaza relaciones entre organizaciones distintas.
- **Telemetría sin pérdidas ni duplicados:** cada mensaje MQTT se confirma recién después de guardarlo, y los reenvíos se descartan con una clave única.
- **Datos atrasados bien ubicados:** quedan en el historial y suman a los reportes, sin pisar la última ubicación ni disparar alertas viejas.
- **Hectáreas calculadas con PostGIS:** se mide la superficie cubierta dentro del lote, así que repetir una pasada no la cuenta dos veces.
- **Reportes sobre 1,5 millones de eventos:** un resumen diario bajó la consulta de unos 8 segundos a menos de 10 milisegundos.

El resto está en [Decisiones técnicas](#decisiones-técnicas).

## Stack

Java 21, Spring Boot 4, PostgreSQL 17 con PostGIS, Flyway, MQTT con Mosquitto, Testcontainers y GitHub Actions. El frontend usa React, TypeScript, Vite, Tailwind, shadcn/ui, TanStack Query, Leaflet y Recharts. El simulador es de Python.

## Arquitectura

El backend es un monolito modular: una sola aplicación, dividida por dominios.

```mermaid
flowchart LR
    sim["Simulador<br/>Python"] -->|"MQTT, QoS 1"| broker["Mosquitto"]
    web["Dashboard<br/>React"] -->|"HTTP + JWT"| nginx["nginx<br/>sirve el frontend"]

    subgraph backend["Backend: Spring Boot"]
        telemetry["telemetry<br/>ingesta y estados"]
        alerts["alerts<br/>reglas y alertas"]
        api["API REST<br/>auth, fleet, telemetry,<br/>alerts, maintenance,<br/>operations, analytics"]
        jobs["Tareas programadas<br/>conectividad, avance,<br/>mantenimiento y<br/>resumen diario"]
        telemetry -->|eventos| alerts
    end

    broker --> telemetry
    nginx -->|"/api"| api
    telemetry --> db[("PostgreSQL<br/>+ PostGIS")]
    alerts --> db
    api --> db
    jobs --> db
```

Así se procesa cada mensaje de telemetría:

```mermaid
flowchart TD
    msg["Mensaje MQTT"] --> valid{{"¿Datos válidos y dispositivo activo?"}}
    valid -->|no| reject["Se descarta"]
    valid -->|sí| machine["Buscar la máquina de ese momento<br/>y calcular el estado operativo"]
    machine --> dup{{"¿Ya estaba guardado?"}}
    dup -->|sí| ignore["Se ignora"]
    dup -->|no| save["Guardar en el historial"]
    save --> latest{{"¿Es la medición más nueva?"}}
    latest -->|sí| current["Actualizar el estado actual<br/>y evaluar las alertas*"]
    latest -->|"no, llegó atrasada"| history["Queda solo en el historial"]
```

\* Las alertas se evalúan solo si la medición tiene 5 minutos o menos.

### Entidades

Todas las tablas de negocio tienen `organization_id`. Para que se lea mejor, los diagramas muestran esa relación solo en las principales y omiten las tablas internas de cálculo.

**Organización y flota**

```mermaid
erDiagram
    organizations ||--o{ clients : tiene
    organizations ||--o{ users : tiene
    organizations ||--o{ operators : tiene
    organizations ||--o{ machines : tiene
    organizations ||--o{ devices : tiene
    clients ||--o{ establishments : tiene
    establishments ||--o{ fields : contiene
    users |o--o| operators : "ficha de"
    operators ||--o{ operator_assignments : historial
    machines ||--o{ operator_assignments : historial
    machines ||--o{ device_installations : historial
    devices ||--o{ device_installations : historial
```

**Telemetría, alertas y mantenimiento**

```mermaid
erDiagram
    devices ||--o{ telemetry_events : mide
    machines ||--o{ telemetry_events : registra
    machines ||--o| machine_status : "estado actual"
    machines |o--o{ alert_rules : "regla propia"
    machines ||--o{ alerts : genera
    machines ||--o{ maintenance_plans : tiene
    machines ||--o{ maintenance_records : recibe
    maintenance_plans |o--o{ alerts : avisa
    maintenance_plans |o--o{ maintenance_records : cumple
```

**Órdenes y reportes**

```mermaid
erDiagram
    establishments ||--o{ work_orders : ubica
    fields |o--o{ work_orders : ubica
    machines ||--o{ work_orders : realiza
    operators ||--o{ work_orders : realiza
    work_orders ||--o{ work_sessions : "se divide en"
    work_orders |o--o{ machine_daily_usage : resume
    machines ||--o{ machine_daily_usage : resume
```

## Cómo ejecutarlo

Los comandos son para PowerShell. Los dos primeros pasos valen tanto para ver la demo como para desarrollar.

1. Crear el archivo de configuración local:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Generar el secreto con el que se firman los tokens:

   ```powershell
   $b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); (Get-Content .env) -replace '^JWT_SECRET=.*', "JWT_SECRET=$([Convert]::ToBase64String($b))" | Set-Content .env -Encoding ascii
   ```

### Demo completa

Solo requiere Docker. Construye y levanta la base, el broker, el backend, el frontend y el simulador:

```powershell
docker compose --profile demo up -d --build --wait
```

El dashboard queda en <http://localhost:3000>, con las máquinas en movimiento, y la documentación de la API en <http://localhost:3000/swagger-ui.html>. Se ingresa con `demo@agrometry.local` y la clave definida en `DEMO_ADMIN_PASSWORD`. Los reportes pueden tardar un minuto en mostrar datos la primera vez. El puerto se cambia con `WEB_PORT`.

Para detenerla sin perder los datos:

```powershell
docker compose --profile demo down
```

Usa la misma base y el mismo broker que el modo de desarrollo. No conviene tener los dos backends corriendo a la vez, porque se quitan la conexión con el broker entre sí.

### Desarrollo

Requiere Java 21, Node.js 24 y Docker.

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

   Carga dos establecimientos en Córdoba con sus lotes y tres máquinas con operador, dispositivo y un plan de mantenimiento cada una: uno vencido, uno próximo y uno al día. También carga órdenes de trabajo en curso, pendientes y terminadas, con sus recorridos anteriores, y el consumo y el ralentí de esos días para los reportes. Se ingresa con `demo@agrometry.local` y la clave definida en `DEMO_ADMIN_PASSWORD`. Si los datos ya existen, no los duplica.

5. Con el backend en perfil `demo`, iniciar el simulador desde la carpeta `simulator` (requiere Python 3.10 o posterior):

   ```powershell
   python -m venv .venv
   .venv\Scripts\python -m pip install -r requirements.txt
   .venv\Scripts\python main.py
   ```

6. Iniciar el frontend desde la carpeta `frontend`:

   ```powershell
   npm install
   npm run dev
   ```

   El dashboard queda en <http://localhost:5173>. Vite redirige `/api` al backend en el puerto 8080; para usar otro, definir `API_URL`.

La documentación de la API queda en <http://localhost:8080/swagger-ui.html>.

## Tests

Usan una base PostGIS y un broker Mosquitto reales con Testcontainers, así que Docker tiene que estar corriendo. Desde `backend`:

```powershell
.\mvnw clean verify
```

Los del frontend no necesitan Docker. Desde `frontend`:

```powershell
npm run lint
npm test
npm run build
```

## API

| Método | Endpoint | Acceso |
|---|---|---|
| POST | `/api/auth/register` | Público, con límite de pedidos. Crea la organización y su administrador |
| POST | `/api/auth/login` | Público, con límite de pedidos y de fallos por email |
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
| GET | `/api/machines/{id}/telemetry` | Historial de mediciones: todos. Se filtra con `from` y `to` en UTC |
| GET | `/api/machines/{id}/track` | Recorrido de hasta 24 horas, con 2000 puntos como máximo: todos. Requiere `from` y `to` |
| GET | `/api/machines/{id}/telemetry/series` | Promedios por intervalo y temperatura máxima, para gráficos: todos. Requiere `from` y `to`, hasta 24 horas |
| GET | `/api/machines/{id}/status` | Último estado, ubicación y conectividad: todos |
| GET | `/api/fleet/overview` | Resumen y estado de las máquinas activas: todos |
| GET | `/api/alerts` | Alertas, primero las activas: todos. Se filtra con `status` y `machineId` |
| PATCH | `/api/alerts/{id}/resolve` | Resolver a mano: administrador, gerente y técnico |
| GET, POST | `/api/maintenance/plans` | Planes, primero los más urgentes. Consulta: todos. Alta: administrador, gerente y técnico. Se filtra con `machineId` |
| PUT | `/api/maintenance/plans/{id}` | Cambiar un plan o darlo de baja: administrador, gerente y técnico |
| GET, POST | `/api/maintenance/records` | Servicios realizados. Consulta: todos. Alta: administrador, gerente y técnico. Se filtra con `machineId` |
| GET | `/api/alert-rules` | Reglas vigentes: todos. Con `machineId`, las de esa máquina |
| PUT, DELETE | `/api/alert-rules/{type}` | Cambiar una regla o volver a la anterior: administrador y gerente. Con `machineId`, solo para esa máquina |
| GET, POST | `/api/work-orders` | Órdenes de trabajo. Consulta: todos, se filtra con `status`. Alta: administrador y gerente |
| PUT | `/api/work-orders/{id}` | Editar una orden pendiente: administrador y gerente |
| POST | `/api/work-orders/{id}/start`, `/pause`, `/finish` | Iniciar o reanudar, pausar y terminar: administrador, gerente y el operador asignado |
| POST | `/api/work-orders/{id}/cancel` | Cancelar: administrador y gerente |
| GET | `/api/analytics/usage` | Horas, combustible, hectáreas y L/ha por máquina: todos. Requiere `from` y `to`, días locales incluidos, hasta 31 |

## Telemetría

Los dispositivos publican en `org/{organizationId}/devices/{serialNumber}/telemetry` con QoS 1:

```json
{
  "sequenceNumber": 1204,
  "measuredAt": "2026-12-30T14:05:00Z",
  "latitude": -33.0791,
  "longitude": -64.1882,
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

### Estados

| Estado operativo | Condición |
|---|---|
| `DETENIDA` | Motor apagado |
| `RALENTI` | Motor encendido, a menos de 1 km/h |
| `TRABAJANDO` | En movimiento con el implemento activo. Sin ese sensor, hasta 20 km/h y dentro de un lote |
| `EN_TRANSPORTE` | Cualquier otro movimiento |

Si faltan sensores para decidir, se conserva el último estado conocido. La conectividad (`EN_LINEA` o `SIN_COMUNICACION`) va aparte: cambia a los 30 minutos sin mensajes, o a los 2 en el perfil `demo`.

### Alertas

| Regla | Valor inicial | Duración |
|---|---|---|
| `TEMPERATURA_MOTOR` | más de 105 °C | 60 s |
| `COMBUSTIBLE_BAJO` | menos de 15 % | 60 s |
| `PRESION_ACEITE` | menos de 1 bar, con el motor encendido | 10 s |
| `TENSION_BATERIA` | menos de 12,5 V, con el motor encendido | 60 s |
| `SIN_COMUNICACION` | el umbral de conectividad | no aplica |

Los valores son ilustrativos y se cambian desde el dashboard, para toda la flota o para una máquina. Una alerta se cierra sola cuando el valor vuelve a ser normal durante el mismo tiempo, o a mano.

El detalle está en [docs/plan-etapa-5.md](docs/plan-etapa-5.md).

### Mantenimiento

Un plan se repite cada cierta cantidad de horas, de días o de ambas, y vence lo que ocurra primero. Las horas actuales son el mayor valor entre las cargadas a mano y el último horómetro recibido.

| Estado | Intervalo usado |
|---|---|
| `AL_DIA` | menos del 85 % |
| `PROXIMO` | desde el 85 %. Genera una advertencia |
| `VENCIDO` | 100 % o más. La misma alerta pasa a crítica |

La alerta se resuelve al registrar el servicio, no a mano. Un servicio sin plan se guarda como correctivo.

### Órdenes de trabajo

Una orden pasa por `PENDIENTE`, `EN_CURSO`, `PAUSADA` y `TERMINADA`, o se cancela. Mientras está en curso, cada minuto se estiman las hectáreas con el recorrido y el ancho de labor de la máquina. Sin ese ancho no se informan. El operador solo maneja las órdenes de la ficha vinculada a su usuario. Se crean y se siguen en `/ordenes`, también desde el celular.

### Uso de la flota

El reporte se ve en `/reportes`, por los últimos 7 o 30 días o por fechas a elección. Suma, por máquina y por día local, las horas trabajando, en transporte y en ralentí, y los litros según el consumo informado. Una tarea actualiza el resumen cada minuto. Si pasan más de 60 segundos entre dos mediciones, ese tramo no se cuenta.

| `fuelCoverage` | Tiempo con motor encendido que tiene medición de consumo |
|---|---|
| `COMPLETA` | desde el 95 % |
| `PARCIAL` | menos. Los litros son solo los medidos |
| `SIN_DATOS` | nada. Los litros van en `null`, no en cero |

El L/ha es estimado y usa solo los litros consumidos en órdenes con hectáreas. Por eso puede no coincidir con dividir el combustible total por la superficie. No se informa si falta el ancho de labor o si la cobertura no es completa.

"Exportar CSV" descarga el período en pantalla, con una fila por máquina. Usa punto y coma y coma decimal, como espera Excel en español. Los datos que faltan quedan vacíos, con el motivo en la columna de observaciones.

### Simulador

Pide las máquinas y los lotes a la API y recorre cada lote en pasadas según el ancho de labor. Los traslados van por los bordes de los lotes, no en línea recta. Los lotes se leen al arrancar: si los cambiás, reinicialo. Cada máquina cambia de escenario cada 5 minutos. Para usar uno solo:

```powershell
.venv\Scripts\python main.py --escenario corte
```

Los escenarios son `trabajo`, `transporte`, `corte`, `duplicados`, `desorden`, `temperatura` y `combustible`. Con `--help` se ven las demás opciones. Los tests se corren desde la misma carpeta:

```powershell
.venv\Scripts\python -m unittest
```

El detalle está en [docs/plan-etapa-3.md](docs/plan-etapa-3.md).

## Etapas

1. **Base (lista):** Docker, Flyway, JWT, organizaciones, usuarios y CI.
2. **Flota (lista):** clientes, establecimientos, lotes, máquinas, operadores y dispositivos. Los lotes se dibujan y corrigen desde el mapa, en `/lotes`.
3. **Telemetría (lista):** simulador, MQTT, duplicados, datos atrasados y estados.
4. **Dashboard (lista):** mapa en vivo, recorridos y gráficos. Detalle en [docs/plan-etapa-4.md](docs/plan-etapa-4.md).
5. **Alertas y mantenimiento (lista):** reglas con duración, alertas sin repetir y servicios por horas. Detalle en [docs/plan-etapa-5.md](docs/plan-etapa-5.md).
6. **Operaciones y analítica (lista):** órdenes de trabajo con hectáreas estimadas, y reportes de horas, consumo y ralentí, que se exportan a CSV. Detalle en [docs/plan-etapa-6.md](docs/plan-etapa-6.md).

## Decisiones técnicas

- **Aislamiento entre organizaciones:** el `organizationId` sale siempre del token firmado. Un recurso de otra organización devuelve 404.
- **Aislamiento también en la base:** las claves foráneas incluyen `organization_id`, así que PostgreSQL rechaza relaciones entre organizaciones distintas.
- **Superficie calculada:** las hectáreas de un lote son una columna generada por PostGIS a partir del polígono. No se pueden cargar a mano ni quedar desactualizadas.
- **Límites dibujados en el mapa:** los puntos se ajustan a los lotes vecinos para compartir el alambrado sin huecos. El editor evita que los lados se crucen, pero la validación que cuenta es la del backend, y la base la repite.
- **Asignaciones con historial:** cambiar de operador o dispositivo cierra el registro anterior y abre otro. Un índice único parcial garantiza una sola asignación vigente, incluso con solicitudes simultáneas.
- **Telemetría sin pérdidas ni duplicados:** el backend confirma cada mensaje recién después de guardarlo, y Mosquitto conserva los pendientes si el backend está caído. Los reenvíos se descartan con una clave única.
- **Datos atrasados:** se atribuyen a la máquina que tenía el dispositivo al momento de medir, y no pisan la última ubicación.
- **Estado guardado en cada evento:** se calcula al recibirlo con sus propias mediciones, así que los datos atrasados también quedan bien clasificados para los reportes.
- **PostGIS solo cuando hace falta:** la consulta de si la máquina está en un lote se hace únicamente si no hay sensor de implemento y la velocidad es de labor.
- **Traslados simulados con Dijkstra:** el grafo son los bordes de los lotes y los pasos entre ellos, así que se adapta a lo que se dibuje en el editor. Con un GPS real no hace falta: se muestran las posiciones recibidas.
- **Un solo origen en Docker:** nginx sirve el frontend y redirige `/api` al backend, que no publica ningún puerto ni necesita CORS.
- **Arranque en orden:** el backend figura como disponible recién cuando terminó de cargar la demo. El frontend y el simulador esperan a eso, no a que se abra el puerto.
- **Permisos en el broker:** no hay acceso anónimo. El backend solo puede leer y el simulador solo puede publicar.
- **Login sin pistas:** un email inexistente y una contraseña incorrecta devuelven el mismo error.
- **Ingresos limitados en dos capas:** nginx acepta 10 pedidos por minuto por IP entre login y registro, con una ráfaga de 10. El backend bloquea un email durante 15 minutos tras 10 fallos, aunque los intentos vengan de muchas IP. También bloquea los emails inexistentes, para no revelar cuáles están registrados.
- **Errores uniformes:** toda la API responde con `ProblemDetail`, incluidos los errores de seguridad.
- **Alertas sin repetir:** un índice único parcial permite una sola alerta activa por máquina y tipo; si la condición sigue, se actualiza la existente.
- **Alertas sin datos viejos:** solo se evalúa la medición más nueva y de hasta 5 minutos. La duración vuelve a contar si faltan más de 2 minutos de datos.
- **Reglas fuera de la ingesta:** se evalúan con un evento, después de guardar. Una falla en una regla no hace perder la medición.
- **Estado de mantenimiento calculado:** no se guarda, porque cambia solo con el paso de los días. Se obtiene al consultar, a partir del último servicio y las horas actuales.
- **Una alerta por plan:** en mantenimiento la unicidad es por plan y no por máquina, para que un servicio vencido no oculte a otro.
- **Fechas de servicio en hora argentina:** son días y no instantes. En UTC, un servicio cargado a las 22 quedaría con la fecha del día siguiente.
- **Hectáreas por superficie cubierta:** PostGIS ensancha el recorrido al ancho de labor y lo recorta con el lote. Multiplicar distancia por ancho contaría dos veces las superposiciones.
- **Avance recalculado desde cero:** así los datos atrasados suman sin un tratamiento especial, incluso hasta 7 días después de terminar la orden.
- **Litros y hectáreas del mismo trabajo:** el L/ha solo usa lo consumido dentro de las órdenes. Con el combustible total, trabajar sin una orden lo inflaría.
- **Resumen diario para los reportes:** sumar 30 días de tres máquinas, 1,5 millones de eventos, llevaba unos 8 segundos. Con el resumen son menos de 10 milisegundos. Solo se recalculan los días con eventos nuevos, incluidos los atrasados.
- **CSV generado en el navegador:** el reporte ya llega completo, así que el archivo coincide con la pantalla sin repetir la consulta. Un código de máquina que empieza como fórmula se exporta como texto, para que la planilla no lo ejecute.
- **Consultas reducidas en la base:** un día de una máquina son unos 17.000 eventos. PostgreSQL los reduce a 2000 puntos para el recorrido y a 300 intervalos para los gráficos, usando el índice por máquina y fecha.
- **Cortes a la vista:** el recorrido y los gráficos se interrumpen si faltan más de 5 minutos de datos, en lugar de unir los extremos.
- **Mapa por consulta periódica:** el dashboard pide el estado de la flota cada 5 segundos, igual que el simulador. A esta escala, WebSocket suma complejidad sin una mejora visible.
- **Usuario verificado en cada petición:** el rol y la baja se leen de la base y no del token, así que valen desde la petición siguiente. Cuesta una consulta por clave primaria, sin caché para que el corte sea inmediato.
- **Token en `sessionStorage`:** se conserva al recargar y se borra al cerrar la pestaña. Queda expuesto ante un XSS; una cookie `HttpOnly` lo evitaría, pero requiere protección CSRF.
- **Limitaciones conocidas:** el contador de ingresos fallidos está en la memoria del backend: se pierde al reiniciar y, con varias instancias, habría que llevarlo a Redis. Quien conozca un email puede bloquear sus ingresos con intentos fallidos, aunque no corta las sesiones abiertas. Detrás de otro proxy, nginx necesita `real_ip` para distinguir las IP. Además, cerrar sesión borra el token del navegador pero no lo revoca: una copia sirve hasta que expira, una hora después de emitido.

## Licencia

[MIT](LICENSE)
