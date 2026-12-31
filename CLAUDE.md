# CLAUDE.md — Agrometry (Gestión de Flotas y Telemetría Agrícola)

Este archivo define las reglas de arquitectura, flujo de trabajo y comportamiento de asistencia para el desarrollo de **Agrometry**, un proyecto de portfolio AgTech enfocado en contratistas rurales.

---

## 1. Rol y Estilo de Comunicación del Asistente (CRÍTICO)

* **Idioma:** Respondé siempre en **español** (rioplatense/neutro claro).
* **Instrucciones paso a paso ("Qué tenés que hacer vos"):** Cada vez que necesite ejecutar una acción manual (levantar Docker, configurar variables de entorno, correr migraciones, probar endpoints o hacer commits), cerrá tu respuesta con una sección titulada **`### Qué tenés que hacer vos`** detallando los comandos exactos uno por uno en bloques de código separados para poder copiarlos y ejecutarlos fácilmente.
* **Explicaciones para entrevistas técnicas:** Cada vez que implementes una decisión técnica relevante (ej. consultas espaciales PostGIS, idempotencia en MQTT, índices compuestos, aislamiento multitenant con JWT, manejo de datos fuera de orden), incluí una breve sección **`### Qué cambió y por qué importa (Enfoque Entrevista)`** explicando en lenguaje claro qué se hizo, qué problema resuelve y cómo defenderlo ante un reclutador o Tech Lead.
* **Flujo de trabajo incremental:** Antes de escribir código para una feature nueva, proponé primero un plan breve de archivos a crear/modificar y esperá mi aprobación.

---

## 2. Reglas de Git y Control de Versiones

* **PROHIBICIÓN ESTRICTA:** Nunca ejecutes `git commit`, `git push`, `git reset` ni modifiques el historial de Git por tu cuenta. Dejá todos los cambios listos en el working directory para que yo los revise.
* **Entrega de comandos de Commit:** Al finalizar cada tarea verificada, entregame dentro de **`### Qué tenés que hacer vos`** los comandos exactos de `git add`, `git commit -m "..."` (usando Conventional Commits en español, ej. `feat(telemetry): ...`, `fix(auth): ...`, `test(fleet): ...`) y `git push` listos para copiar y pegar.
* **Sin Co-Authored-By:** Nunca incluyas etiquetas `Co-Authored-By: Claude` en los mensajes de commit sugeridos.

---

## 3. Stack Tecnológico y Versiones

### Backend
* **Lenguaje:** Java 21 LTS
* **Framework:** Spring Boot 4.x (Monolito modular)
* **Seguridad:** Spring Security + JWT (stateless)
* **Persistencia:** Spring Data JPA / Hibernate + Hibernate Spatial (JTS)
* **Validación:** Bean Validation (`jakarta.validation`)
* **Build Tool:** Maven (`./mvnw`)
* **Documentación:** springdoc-openapi (Swagger UI)

### Base de Datos & Mensajería
* **Motor:** PostgreSQL 17 + extensión **PostGIS** (imagen `postgis/postgis`)
* **Migraciones:** Flyway (`src/main/resources/db/migration`, archivos `V1__...sql`)
* **Broker MQTT:** Eclipse Mosquitto
* **Cliente MQTT Java:** Eclipse Paho

### Frontend
* **Core:** React + TypeScript + Vite
* **Estilos y UI:** Tailwind CSS + shadcn/ui
* **Routing:** React Router
* **Estado / Fetching:** TanStack Query
* **Mapas y Gráficos:** Leaflet (`react-leaflet`) + Recharts

### Simulador e Infraestructura
* **Simulador:** Python 3 (`paho-mqtt`) para generación de escenarios agrícolas coherentes.
* **Contenedores:** Docker y Docker Compose (`docker-compose.yml` en la raíz).
* **CI/CD:** GitHub Actions.

---

## 4. Arquitectura y Reglas de Diseño (Monolito Modular)

Organizá el backend por dominios funcionales dentro de `com.agrometry`:
* `auth` (Usuarios, roles, organizaciones, JWT)
* `fleet` (Clientes del contratista, establecimientos, lotes/polígonos, máquinas, operadores, dispositivos telemáticos)
* `telemetry` (Suscriptor MQTT, validación, deduplicación, cálculo de estados operativos)
* `alerts` (Motor de reglas, evaluación de umbrales y duración, alertas activas)
* `maintenance` (Planes preventivos, registros de servicio, costos)
* `operations` (Órdenes de trabajo, sesiones, avance en hectáreas)
* `analytics` (Consumo de combustible, horas productivas vs. ralentí, reportes)
* `common` (Excepciones globales, configuración de seguridad/MQTT, utilidades espaciales)

### Reglas de Código y Negocio Innegociables
1. **Aislamiento Multitenant (CRÍTICO):** Toda entidad de negocio pertenece a una `Organization`. Ningún usuario puede consultar, modificar o eliminar recursos de otra organización bajo ninguna circunstancia. Filtrá siempre por el `organizationId` extraído del contexto de seguridad (JWT), nunca confíes solo en el ID enviado en la URL o body.
2. **DTOs obligatorios:** Nunca expongas entidades JPA directamente en los Controllers. Usá Java `record` para Request/Response DTOs con validaciones explícitas.
3. **Timestamps en UTC:** Todas las fechas y horas (`Instant` / `OffsetDateTime`) se almacenan y transmiten en UTC.
4. **Separación de fechas en telemetría:** `TelemetryEvent` debe distinguir estrictamente `measuredAt` (cuándo ocurrió en el campo) de `receivedAt` (cuándo llegó al servidor) para soportar máquinas que recuperan señal y envían datos atrasados o fuera de orden. Los datos atrasados se guardan en el historial, pero no pisan la última ubicación ni el estado actual, ni disparan alertas como si fueran nuevos.
5. **Idempotencia en MQTT:** Todo mensaje de telemetría debe incluir un identificador único o clave natural `(deviceId, measuredAt, sequenceNumber)` para descartar duplicados sin fallar.
6. **Estados operativos vs. Conectividad:** Si una máquina deja de transmitir por más del umbral configurado (ej. 30 minutos), su **conectividad** pasa a `SIN_COMUNICACION`, conservando su última ubicación y último estado operativo conocido (nunca asumir que está `DETENIDA` por falta de señal). Conectividad y estado operativo son campos separados, y "Alerta" no es un estado: una máquina puede estar `TRABAJANDO` y tener alertas activas.
7. **Manejo de errores centralizado:** Usá `@RestControllerAdvice` devolviendo respuestas estándar (`ProblemDetail` o formato uniforme de error) sin filtrar stacktraces al cliente.
8. **Código limpio:** Evitá comentarios obvios que describan qué hace una línea; comentá únicamente reglas de negocio complejas o decisiones técnicas no evidentes.

### Decisiones de Dominio Acordadas
* **Clientes:** el contratista trabaja en campos ajenos. Cada `Establishment` pertenece a un `Client` de la organización.
* **Telemetría tipada:** las variables habituales van en columnas tipadas y las poco comunes en JSONB. No usar una tabla genérica de mediciones individuales.
* **Ancho de labor:** se registra en la máquina o implemento. Sin ese dato no se informan hectáreas trabajadas ni L/ha, y si se calculan se muestran como estimadas.
* **Base desde el inicio:** PostGIS, Docker, tests y CI forman parte de todas las etapas.
* **Recursos ajenos:** pedir un recurso de otra organización devuelve 404, no 403, para no revelar que existe.

---

## 5. Estrategia de Testing (Flujo en 2 Pasos)

Cuando te pida tests para un servicio o funcionalidad:
1. **Paso 1 (Propuesta):** Analizá la clase y proponeme una lista de **5 a 7 casos de prueba en español** (cubriendo camino feliz, datos inválidos, aislamiento entre organizaciones y casos borde como mensajes duplicados o fuera de orden). **No escribas código todavía.**
2. **Paso 2 (Implementación):** Una vez que yo apruebe la lista, escribí los tests usando JUnit 5, Mockito / MockMvc y **Testcontainers** (para consultas espaciales PostGIS e índices en PostgreSQL) siguiendo estrictamente el patrón **Arrange - Act - Assert**.

### Comandos de Verificación
* Backend tests: `./mvnw test`
* Backend build: `./mvnw clean verify`
* Frontend build & lint: `npm run build` y `npm run lint`

---

## 6. Reglas Adicionales de Seguridad, Resiliencia y Demo

9. **Seguridad en MQTT y Dispositivos:**
   * Mosquitto debe requerir autenticación (usuario/contraseña) tanto para el backend como para el simulador (no usar `allow_anonymous true` en configuración final).
   * Tópicos estructurados por organización y dispositivo: `org/{organizationId}/devices/{deviceSerial}/telemetry`.
   * Antes de procesar un evento MQTT, el backend debe verificar que el dispositivo exista, esté activo (`ACTIVE`) y pertenezca a la organización indicada en el tópico.
10. **Gestión de Secretos y Variables de Entorno:**
    * Nunca hardcodear contraseñas, tokens ni el `JWT_SECRET` en `application.yml` o `docker-compose.yml`. Usar placeholders con valores por defecto seguros solo para desarrollo local (ej. `${JWT_SECRET}`) y mantener un archivo `.env.example` versionado con `.env` en `.gitignore`.
11. **Detección Activa de Pérdida de Comunicación (`@Scheduled`):**
    * Implementar una tarea programada (`@Scheduled`) que revise periódicamente `lastCommunicationAt` de las máquinas activas. Si supera el umbral sin recibir paquetes (ej. 30 minutos), cambiar su conectividad a `SIN_COMUNICACION` (sin tocar el estado operativo) y disparar la alerta correspondiente.
12. **Deduplicación / Cooldown de Alertas:**
    * Nunca generar alertas repetidas en bucle por una misma condición sostenida. Antes de crear una alerta nueva, verificar si ya existe una alerta `ACTIVA` (no resuelta) del mismo tipo para esa máquina; si existe, actualizar su última detección o valor máximo en lugar de duplicarla.
13. **Datos Semilla para Demo Inmediata (Profile `demo`):**
    * Incluir un `DataSeeder` (activado con perfil `demo` o en el arranque inicial idempotente) que cargue una organización de ejemplo, un usuario administrador de prueba, 2 establecimientos con polígonos reales de lotes agrícolas (ej. zona pampeana / Córdoba) y 3 máquinas listas para que al levantar `docker-compose up` y correr el simulador el dashboard muestre actividad al instante.

---

## 7. Gestión de Contexto y Cierre de Sesiones

* **Recordatorio de limpieza (`/clear`):** Cada vez que terminemos una funcionalidad verificada y me entregues los comandos de `git commit` en la sección **`### Qué tenés que hacer vos`**, agregá al final de esa misma sección una línea recordándome ejecutar `/clear` en Claude Code antes de arrancar la siguiente tarea.
* **Alerta de sesión larga:** Si notás que el hilo actual acumuló demasiados cambios de distintos módulos o el contexto se está saturando, avisame explícitamente para cerrar esta tarea, hacer commit y pasar a una sesión limpia.
