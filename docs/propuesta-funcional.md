# Agrometry -- Investigación y propuesta funcional

**Documento de definición del proyecto**\
**Versión:** 1.0\
**Tipo:** Proyecto de portfolio AgTech\
**Enfoque:** Gestión de flotas y telemetría de maquinaria agrícola\
**Estado:** Propuesta funcional y técnica inicial

------------------------------------------------------------------------

## 1. Resumen ejecutivo

**Agrometry** será una plataforma web de gestión y telemetría de
maquinaria agrícola, orientada principalmente a contratistas rurales y,
en una evolución posterior, a productores agropecuarios, concesionarios
y empresas de maquinaria.

El sistema permitirá centralizar información de máquinas, operadores,
establecimientos, lotes, operaciones agrícolas, mantenimiento y
telemetría. Su objetivo será ayudar a conocer qué está haciendo cada
máquina, dónde está trabajando, cuánto tiempo opera, cuánto combustible
consume y cuándo necesita mantenimiento.

Agrometry no será solamente un mapa GPS ni un panel con datos de
sensores. La propuesta es construir una plataforma que combine:

-   Gestión de flotas.
-   Monitoreo y almacenamiento de telemetría.
-   Geolocalización e historial de recorridos.
-   Estados operativos.
-   Análisis de combustible y eficiencia.
-   Alertas y diagnósticos.
-   Mantenimiento preventivo.
-   Órdenes de trabajo y operaciones agrícolas.
-   Informes y analítica.

El proyecto se desarrollará inicialmente sin hardware real. Un simulador
en Python generará datos coherentes de maquinaria y los enviará al
backend. La integración con ESP32 y sensores físicos quedará para una
etapa posterior.

### Objetivos del proyecto

1.  Construir una API REST robusta con Java y Spring Boot.
2.  Diseñar una base de datos relacional para una plataforma de gestión
    de flotas.
3.  Implementar recepción y procesamiento de telemetría mediante MQTT.
4.  Desarrollar un dashboard web con React.
5.  Visualizar ubicaciones, recorridos y zonas geográficas.
6.  Crear reglas de alertas y seguimiento de mantenimiento.
7.  Simular escenarios de operación agrícola.
8.  Documentar, probar, contenerizar y desplegar el sistema.

------------------------------------------------------------------------

## 2. Referencias de plataformas existentes

El diseño toma como referencia funcionalidades presentes en plataformas
comerciales de maquinaria y gestión agrícola. La intención no es
replicar productos existentes, sino identificar patrones y necesidades
frecuentes.

### 2.1 John Deere Operations Center

Referencia: [John Deere Operations
Center](https://operationscenter.deere.com/)

Aspectos relevantes para estudiar:

-   Gestión de flotas y máquinas.
-   Planificación y seguimiento de trabajos.
-   Monitoreo de máquinas.
-   Análisis de combustible y utilización.
-   Tiempo en ralentí.
-   Rendimiento y productividad.
-   Intercambio de información de operaciones.

### 2.2 New Holland FieldOps

Referencia: [New Holland](https://www.newholland.com/)

Aspectos relevantes:

-   Monitoreo de maquinaria.
-   Ubicación y estado de equipos.
-   Seguimiento de trabajos.
-   Consumo y rendimiento.
-   Historial operativo.
-   Alertas y mantenimiento.
-   Compatibilidad con diferentes máquinas, según disponibilidad de
    datos.

### 2.3 CLAAS connect

Referencia: [CLAAS connect](https://connect.claas.com/)

Aspectos relevantes:

-   Gestión de máquinas y flotas.
-   Ubicación.
-   Mantenimiento y servicio.
-   Diagnósticos y códigos de error.
-   Informes de rendimiento.
-   Gestión de usuarios y equipos.
-   Intercambio de datos.

### 2.4 Acronex Unimap

Referencia: [Acronex](https://www.acronex.com/)

Referencia especialmente útil por su orientación al mercado agrícola
argentino.

Aspectos relevantes:

-   Telemetría de maquinaria.
-   Monitoreo de pulverizaciones.
-   Visualización de recorridos y trabajos.
-   Mapas e informes de aplicación.

### 2.5 SIMA

Referencia: [SIMA](https://www.sima.ag/)

Aspectos relevantes:

-   Registro de actividades agrícolas.
-   Órdenes de trabajo.
-   Asignación de máquinas y responsables.
-   Seguimiento de insumos y labores.
-   Monitoreo y análisis de operaciones.

### 2.6 Auravant

Referencia: [Auravant](https://www.auravant.com/)

Aspectos relevantes:

-   Gestión de información agrícola.
-   Lotes y datos geoespaciales.
-   Gestión de actividades.
-   Insumos y operaciones.
-   Integración de información para la toma de decisiones.

### Conclusión de la investigación funcional

Las áreas que aparecen recurrentemente en estas plataformas son:

1.  Monitoreo de máquinas y flotas.
2.  Análisis de rendimiento y consumo.
3.  Seguimiento GPS y geolocalización.
4.  Mantenimiento y alertas.
5.  Gestión de trabajos agrícolas.
6.  Historial, informes e integración de datos.

Estas áreas constituyen la base funcional de Agrometry.

------------------------------------------------------------------------

## 3. Usuarios objetivo y alcance comercial

### Público inicial recomendado: contratistas rurales

El escenario inicial recomendado es una empresa contratista que
administra distintas máquinas, operadores y trabajos en varios
establecimientos.

Este escenario permite desarrollar casos de uso variados:

-   Una empresa posee varias máquinas.
-   Las máquinas pueden ser de distintas marcas y tipos.
-   Los operadores pueden cambiar de máquina.
-   Los trabajos se realizan en distintos establecimientos y lotes.
-   Las máquinas se trasladan entre campos.
-   La empresa necesita conocer horas, consumo, rendimiento y costos.
-   El administrador necesita controlar mantenimiento y disponibilidad.

### Evolución del público objetivo

En versiones posteriores, Agrometry podría contemplar:

-   Productores agropecuarios que administran su propia maquinaria.
-   Concesionarios que realizan seguimiento de equipos y servicio
    técnico.
-   Empresas de maquinaria que administran flotas de clientes.

La arquitectura debería permitir organizaciones independientes y
aislamiento de datos entre clientes.

------------------------------------------------------------------------

## 4. Módulos funcionales

## 4.1 Gestión de organizaciones, usuarios y permisos

Cada organización tendrá sus propios usuarios, máquinas,
establecimientos y datos.

Roles propuestos:

  -----------------------------------------------------------------------
  Rol                                 Permisos principales
  ----------------------------------- -----------------------------------
  Administrador                       Acceso completo a la organización y
                                      configuración

  Gerente de flota                    Máquinas, operadores, informes,
                                      operaciones y alertas

  Operador                            Consulta de máquinas y registro de
                                      operaciones asignadas

  Técnico                             Mantenimiento, diagnósticos y
                                      reparaciones
  -----------------------------------------------------------------------

Requisitos:

-   Registro e inicio de sesión.
-   Autenticación con JWT.
-   Autorización por roles.
-   Aislamiento de datos por organización.
-   Gestión de usuarios.
-   Registro de auditoría de acciones importantes.
-   Recuperación y renovación de credenciales, si se incorpora el flujo
    correspondiente.

**Requisito crítico:** un usuario de una organización no debe poder
consultar ni modificar datos de otra organización, aunque intente
cambiar identificadores en una URL o en el cuerpo de una solicitud.

## 4.2 Gestión de establecimientos y lotes

Permitir registrar los espacios donde se realizan las operaciones.

Datos de establecimiento:

-   Nombre.
-   Organización propietaria.
-   Ubicación.
-   Superficie total, si se conoce.
-   Observaciones.

Datos de lote:

-   Nombre o identificador.
-   Establecimiento.
-   Superficie en hectáreas.
-   Cultivo actual, opcional.
-   Geometría o polígono del lote.
-   Observaciones.

Funcionalidades:

-   CRUD de establecimientos.
-   CRUD de lotes.
-   Visualización de lotes en un mapa.
-   Asociación de órdenes de trabajo con lotes.
-   Consulta de historial de operaciones por lote.

## 4.3 Gestión de maquinaria

Cada máquina tendrá una ficha técnica y operativa.

Datos sugeridos:

  Campo               Ejemplo
  ------------------- ------------------------
  Identificador       TRACTOR-001
  Tipo                Tractor
  Marca               John Deere
  Modelo              6155M
  Año                 2022
  Potencia            155 HP
  Número de serie     Identificador ficticio
  Horas actuales      2.450 h
  Estado              Operativo
  Establecimiento     Campo Norte
  Operador asignado   Juan Pérez

Tipos de máquina iniciales:

-   Tractores.
-   Cosechadoras.
-   Pulverizadoras.
-   Sembradoras.
-   Tolvas.
-   Camiones.
-   Otros vehículos agrícolas.

Funcionalidades:

-   Alta, baja y modificación de máquinas.
-   Consulta de ficha técnica.
-   Asociación de máquina con organización.
-   Asociación de máquina con dispositivos.
-   Asignación de operadores.
-   Registro de cambios de asignación.
-   Historial de estado.
-   Asociación de implementos y accesorios cuando corresponda.

Los campos específicos deben poder variar según el tipo de máquina. No
todos los equipos tienen los mismos sensores ni ofrecen las mismas
variables.

## 4.4 Gestión de operadores

Datos:

-   Nombre y apellido.
-   Identificador interno.
-   Datos de contacto.
-   Organización.
-   Estado.
-   Habilitaciones u observaciones, si corresponde.

Funcionalidades:

-   Registrar operadores.
-   Asignarlos a máquinas.
-   Asignarlos a órdenes de trabajo.
-   Consultar historial de asignaciones.
-   Consultar trabajos realizados.

## 4.5 Gestión de dispositivos telemáticos

Una máquina puede tener un dispositivo telemático asociado. El
dispositivo puede reemplazarse durante la vida útil de la máquina.

Datos sugeridos:

-   Identificador del dispositivo.
-   Número de serie.
-   Tipo de dispositivo.
-   Versión de firmware, si está disponible.
-   Fecha de instalación.
-   Estado de conexión.
-   Última comunicación.
-   Máquina asociada.
-   Credenciales o identidad de dispositivo, almacenadas de forma
    segura.

El modelo debe separar la máquina física del dispositivo que transmite
los datos.

## 4.6 Telemetría del motor

Variables que podrían registrarse, según disponibilidad del equipo:

  Parámetro                    Unidad   Importancia
  ---------------------------- -------- -------------
  RPM del motor                rpm      Alta
  Temperatura del motor        °C       Alta
  Presión de aceite            bar      Alta
  Voltaje de batería           V        Media
  Carga del motor              \%       Alta
  Consumo instantáneo          L/h      Alta
  Nivel de combustible         \%       Alta
  Horas de motor               h        Alta
  Temperatura de transmisión   °C       Media
  Presión hidráulica           bar      Media

Consideraciones:

-   No todas las máquinas ofrecen todas las variables.
-   Cada dispositivo debe declarar qué parámetros puede transmitir.
-   Se deben registrar unidades y origen del dato.
-   Se deben validar rangos razonables.
-   Hay que diferenciar valores medidos, calculados y estimados.
-   El consumo instantáneo en litros por hora no es lo mismo que el
    combustible acumulado en litros.

## 4.7 Geolocalización y movimiento

Variables:

  Parámetro           Unidad
  ------------------- ------------------
  Latitud             Grados decimales
  Longitud            Grados decimales
  Velocidad           km/h
  Dirección           Grados
  Altitud             Metros
  Fecha de medición   UTC
  Precisión GPS       Metros

Funcionalidades:

-   Última ubicación conocida.
-   Historial de recorridos.
-   Consulta por máquina y período.
-   Velocidad actual o última velocidad recibida.
-   Distancia recorrida.
-   Tiempo detenido.
-   Entradas y salidas de geocercas.
-   Visualización de establecimientos y lotes.
-   Filtros por máquina, operador, establecimiento y estado.

Tecnologías sugeridas:

-   Leaflet.
-   OpenStreetMap.
-   PostgreSQL.
-   PostGIS en una etapa de consultas espaciales más avanzadas.

## 4.8 Estados operativos

Agrometry debería clasificar el estado de cada máquina mediante reglas
configurables y señales disponibles.

Estados propuestos:

  Estado             Descripción
  ------------------ ---------------------------------------------------------
  Trabajando         Máquina realizando una labor, según señales disponibles
  En ralentí         Motor encendido, sin actividad productiva detectada
  En transporte      Máquina desplazándose sin realizar una labor
  Detenida           Máquina sin movimiento y motor apagado
  Sin comunicación   No se reciben datos dentro del intervalo esperado
  Alerta             Existe una condición anormal que requiere revisión

No se debe inferir que una máquina está detenida solamente porque no
transmite datos. La falta de comunicación es un estado distinto.

Indicadores:

-   Horas totales de motor.
-   Horas productivas.
-   Horas en ralentí.
-   Horas en transporte.
-   Porcentaje de utilización.
-   Tiempo sin comunicación.

Fórmula propuesta:

**Utilización (%) = (Horas productivas / Horas de motor) × 100**

La clasificación de estados debe documentar sus reglas y limitaciones.
Una máquina sin sensor de implemento, por ejemplo, puede no permitir
distinguir con precisión entre trabajo y desplazamiento.

## 4.9 Combustible y eficiencia

Datos y métricas:

-   Consumo instantáneo en L/h.
-   Consumo acumulado.
-   Consumo por jornada.
-   Consumo por máquina.
-   Consumo por operador.
-   Consumo durante transporte.
-   Consumo durante trabajo.
-   Consumo por hectárea, cuando exista una medición confiable de
    superficie trabajada.

Indicadores ilustrativos:

  Indicador                 Ejemplo
  ---------------------- ----------
  Consumo diario               85 L
  Consumo promedio           14 L/h
  Horas trabajadas              6 h
  Tiempo en ralentí           1,2 h
  Consumo por hectárea     7,5 L/ha

Los valores son ficticios y no representan especificaciones de
maquinaria real.

El sistema debe diferenciar mediciones reales de estimaciones. No se
debe presentar un consumo por hectárea como exacto si no se conoce la
superficie efectivamente trabajada.

## 4.10 Mantenimiento preventivo y correctivo

Cada máquina tendrá planes de mantenimiento configurables.

Ejemplo ilustrativo:

  Servicio                  Intervalo de ejemplo
  ----------------------- ----------------------
  Cambio de aceite                         250 h
  Filtros                                  500 h
  Revisión general                       1.000 h
  Inspección hidráulica                  1.000 h

Los intervalos reales deben configurarse según el manual y las
recomendaciones del fabricante para cada modelo.

Funcionalidades:

-   Crear planes de mantenimiento.
-   Registrar servicios realizados.
-   Registrar repuestos y costos.
-   Calcular próximas horas o fechas de servicio.
-   Notificar mantenimientos próximos.
-   Mostrar servicios vencidos.
-   Mantener historial de reparaciones.
-   Calcular costo de mantenimiento por hora de funcionamiento.

## 4.11 Diagnósticos y códigos de error

Registrar eventos de diagnóstico o DTC cuando estén disponibles.

Campos:

-   Código de error.
-   Máquina afectada.
-   Fecha y hora.
-   Descripción.
-   Nivel de severidad.
-   Estado: activo, resuelto o pendiente.
-   Historial de aparición.
-   Observaciones del técnico.
-   Resolución aplicada.

Los códigos reales dependen del fabricante, modelo y sistema
electrónico. Agrometry no debe inventar equivalencias. Puede admitir
códigos genéricos y códigos específicos documentados.

## 4.12 Órdenes de trabajo y operaciones agrícolas

Una máquina no solamente se mueve: realiza tareas. Agrometry debe
permitir registrar y seguir esas operaciones.

Tipos de operaciones:

-   Siembra.
-   Pulverización.
-   Cosecha.
-   Fertilización.
-   Labranza.
-   Transporte.
-   Mantenimiento.

Datos de una orden:

-   Identificador.
-   Tipo de operación.
-   Establecimiento.
-   Lote.
-   Máquina o máquinas asignadas.
-   Operador o responsables.
-   Fecha planificada.
-   Superficie objetivo.
-   Superficie ejecutada.
-   Estado.
-   Observaciones.

Estados posibles:

-   Pendiente.
-   Asignada.
-   En ejecución.
-   Pausada.
-   Completada.
-   Cancelada.

Indicadores:

-   Hectáreas planificadas.
-   Hectáreas realizadas.
-   Porcentaje de avance.
-   Tiempo de trabajo.
-   Combustible consumido, si está disponible.
-   Máquinas y operadores participantes.

Ejemplo ilustrativo:

**Orden OT-00042 -- Siembra de maíz**

-   Establecimiento: Campo Norte.
-   Lote: Lote 4.
-   Máquina: TRACTOR-001.
-   Operador: Juan Pérez.
-   Superficie objetivo: 120 ha.
-   Superficie ejecutada: 78 ha.
-   Avance: 65 %.

## 4.13 Alertas y notificaciones

El sistema debe generar alertas ante condiciones relevantes.

Categorías:

  Categoría       Ejemplo
  --------------- ------------------------
  Motor           Temperatura excesiva
  Combustible     Nivel bajo
  Mantenimiento   Servicio próximo
  GPS             Salida de geocerca
  Operación       Trabajo detenido
  Telemetría      Máquina sin transmitir
  Diagnóstico     Código de error activo

Cada alerta debería contener:

-   Identificador.
-   Organización.
-   Máquina.
-   Tipo.
-   Severidad.
-   Fecha de generación.
-   Parámetro y valor registrado.
-   Umbral configurado.
-   Estado.
-   Responsable.
-   Fecha de resolución.

Reglas configurables:

-   Parámetro a controlar.
-   Condición.
-   Umbral.
-   Duración mínima de la condición.
-   Severidad.
-   Acción o notificación.

Ejemplo hipotético:

-   Parámetro: temperatura del motor.
-   Condición: mayor a 105 °C.
-   Duración: 60 segundos.
-   Severidad: crítica.

El umbral es solamente ilustrativo y debe configurarse según la máquina
y las especificaciones correspondientes.

La duración mínima ayuda a evitar alertas por una lectura aislada o
incorrecta.

## 4.14 Dashboard principal

El dashboard será el centro de operaciones de la empresa.

Indicadores principales:

-   Máquinas registradas.
-   Máquinas operativas.
-   Máquinas trabajando.
-   Máquinas detenidas.
-   Máquinas sin conexión.
-   Alertas activas.
-   Horas trabajadas hoy.
-   Combustible consumido hoy.

Secciones:

1.  Resumen de flota.
2.  Mapa de ubicación de máquinas.
3.  Actividad reciente.
4.  Alertas.
5.  Rendimiento y consumo.
6.  Mantenimiento próximo y vencido.

El dashboard debe priorizar información útil y evitar gráficos
decorativos que no ayuden a tomar decisiones.

## 4.15 Informes y exportaciones

Informes por:

-   Máquina.
-   Operador.
-   Establecimiento.
-   Lote.
-   Tipo de operación.
-   Período.

Contenido posible:

-   Horas de motor.
-   Horas productivas.
-   Tiempo en ralentí.
-   Consumo de combustible.
-   Recorridos.
-   Alertas.
-   Mantenimientos.
-   Trabajos realizados.

Formatos:

-   PDF.
-   Excel.

## 4.16 Funcionalidades avanzadas futuras

Una vez consolidado el núcleo del sistema:

-   Análisis comparativo de eficiencia.
-   Cobertura de lotes y recorridos.
-   Detección estadística de anomalías.
-   Mantenimiento basado en tendencias.
-   Informes avanzados.
-   Aplicación móvil.
-   Integración con sensores físicos.
-   Integración con datos de fabricantes.
-   Integración con sistemas de gestión agrícola.

La inteligencia artificial no es necesaria en la primera versión.
Primero deben existir datos consistentes, reglas transparentes y
suficiente historial.

------------------------------------------------------------------------

## 5. Arquitectura técnica

### 5.1 Enfoque arquitectónico

Se recomienda comenzar con un **monolito modular** en Spring Boot, no
con microservicios.

Motivos:

-   Menor complejidad operativa.
-   Más sencillo de desarrollar y probar.
-   Permite separar responsabilidades por módulos.
-   Adecuado para un proyecto junior.
-   Puede evolucionar si aparecen necesidades reales de escalabilidad.

### 5.2 Stack tecnológico

  Área                Tecnología
  ------------------- -------------------------
  Backend             Java + Spring Boot
  Seguridad           Spring Security + JWT
  Base de datos       PostgreSQL
  Datos geográficos   PostGIS
  Frontend            React + Vite
  Mapas               Leaflet + OpenStreetMap
  Gráficos            Recharts
  Mensajería          MQTT + Mosquitto
  Tiempo real         WebSocket
  Simulador           Python
  Testing             JUnit + Mockito
  Documentación API   Swagger / OpenAPI
  Contenedores        Docker
  CI/CD               GitHub Actions

### 5.3 Diagrama lógico

``` text
                  REACT + VITE
          Dashboard / Mapas / Gestión
                       |
                HTTPS / REST
                 WebSocket
                       |
              JAVA + SPRING BOOT
       ---------------------------------
       | Auth / Organizations          |
       | Fleet Management              |
       | Telemetry Processing          |
       | Alerts Engine                 |
       | Maintenance                   |
       | Operations                    |
       | Analytics / Geofencing        |
       ---------------------------------
                       |
              POSTGRESQL + POSTGIS
                       ^
                       |
                MQTT / Mosquitto
                       ^
                       |
             PYTHON TELEMETRY SIMULATOR
```

### 5.4 Separación de responsabilidades

**REST** se utilizará para:

-   Usuarios.
-   Organizaciones.
-   Máquinas.
-   Operadores.
-   Establecimientos.
-   Lotes.
-   Mantenimientos.
-   Órdenes de trabajo.
-   Consultas e informes.

**MQTT** se utilizará para transportar eventos y mediciones de
telemetría desde dispositivos o simuladores.

**WebSocket** se podrá utilizar para actualizar el dashboard sin
necesidad de consultar repetidamente la API.

No es necesario utilizar MQTT para todas las operaciones del sistema.

------------------------------------------------------------------------

## 6. Estándares y protocolos de referencia

### 6.1 ISO 11783 -- ISOBUS

Referencia: [ISO 11783](https://www.iso.org/)

Es una familia de normas orientada a la comunicación entre tractores,
implementos y dispositivos electrónicos agrícolas.

Es relevante para comprender la interoperabilidad entre maquinaria y
sistemas electrónicos.

Agrometry no intentará implementar ISOBUS en su primera versión. Se
tomará como referencia para comprender el ecosistema de maquinaria
agrícola.

### 6.2 ISO 15143-3

Referencia: [ISO](https://www.iso.org/)

La ISO/TS 15143-3 define un enfoque de intercambio de datos telemáticos
para maquinaria móvil, especialmente en el contexto de equipos de
construcción y movimiento de tierras.

No es un estándar específico de maquinaria agrícola, pero resulta útil
como referencia de interoperabilidad entre proveedores y aplicaciones
externas.

### 6.3 Estrategia de interoperabilidad

Agrometry debería tener un modelo interno normalizado de telemetría.

La información recibida desde diferentes fuentes se transformará a un
formato común. Así, el resto de la aplicación no dependerá del
fabricante o dispositivo que origine el dato.

En una evolución futura se podrán desarrollar adaptadores para:

-   Simulador propio.
-   Dispositivos ESP32.
-   Proveedores de telemetría.
-   Interfaces de fabricantes.
-   Fuentes compatibles con estándares documentados.

No se debe asumir que todas las marcas permiten acceder libremente a sus
datos. La disponibilidad depende del fabricante, modelo, hardware,
permisos y servicios contratados.

------------------------------------------------------------------------

## 7. Modelo de datos inicial

Entidades principales propuestas:

  Entidad                Responsabilidad
  ---------------------- ----------------------------------
  Organization           Empresa propietaria de los datos
  User                   Usuarios
  Role                   Roles y permisos
  Establishment          Establecimientos
  Field                  Lotes
  Machine                Maquinaria
  MachineType            Tipos de máquinas
  Operator               Operadores
  Device                 Dispositivos telemáticos
  TelemetryEvent         Evento de telemetría recibido
  TelemetryMeasurement   Mediciones individuales
  MachineStatus          Estados operativos
  DiagnosticEvent        Diagnósticos
  Alert                  Alertas
  AlertRule              Reglas de alertas
  MaintenancePlan        Planes de mantenimiento
  MaintenanceRecord      Servicios realizados
  WorkOrder              Órdenes de trabajo
  WorkSession            Ejecución de una tarea
  Geofence               Zonas geográficas
  FuelRecord             Registros de combustible
  Attachment             Documentos y fotografías

### Relaciones importantes

-   Una organización tiene muchos usuarios.
-   Una organización tiene muchas máquinas.
-   Una organización tiene muchos establecimientos.
-   Un establecimiento tiene muchos lotes.
-   Una máquina puede tener varios dispositivos a lo largo del tiempo.
-   Una máquina produce muchos eventos de telemetría.
-   Un evento puede contener varias mediciones.
-   Una máquina puede tener varios operadores asignados históricamente.
-   Una máquina tiene muchos registros de mantenimiento.
-   Una máquina puede participar en muchas órdenes de trabajo.
-   Una orden de trabajo puede estar asociada a un lote.
-   Una máquina puede generar muchas alertas.
-   Una organización puede administrar varias geocercas.

### Diseño de telemetría

Se recomienda separar:

**TelemetryEvent:** representa una recepción de datos de un dispositivo.

**TelemetryMeasurement:** representa una variable medida, con valor,
unidad, fecha y referencia al evento.

Cada evento debería incluir:

-   ID del dispositivo.
-   ID de máquina.
-   Fecha de medición.
-   Fecha de recepción.
-   Número de secuencia, si existe.
-   Fuente del dato.
-   Calidad o precisión.
-   Identificador único para detectar duplicados.

La fecha de medición y la fecha de recepción deben ser campos distintos.
Una máquina puede recuperar conectividad y enviar mediciones atrasadas.

Para la primera versión se puede utilizar un esquema tipado para las
variables más habituales. Se debe evitar un modelo excesivamente
genérico que complique las consultas y validaciones.

------------------------------------------------------------------------

## 8. Simulador de maquinaria en Python

El simulador será la fuente inicial de datos de Agrometry.

No debe generar valores completamente aleatorios. Debe representar
comportamientos coherentes según el tipo de máquina y su estado.

Ejemplo ilustrativo:

  Estado         Velocidad     RPM   Consumo
  ------------ ----------- ------- ---------
  Detenido          0 km/h       0     0 L/h
  Ralentí           0 km/h     750     2 L/h
  Transporte       25 km/h   1.800    15 L/h
  Trabajo           8 km/h   2.000    20 L/h

Estos valores son ficticios y sirven solamente para probar el sistema.

### Funcionalidades del simulador

1.  Crear varias máquinas simuladas.
2.  Asignar recorridos GPS.
3.  Cambiar estados operativos.
4.  Generar mediciones periódicas.
5.  Simular consumo de combustible.
6.  Generar situaciones anormales.
7.  Simular desconexiones.
8.  Enviar datos mediante MQTT.
9.  Permitir configurar frecuencia de envío.
10. Permitir iniciar, pausar y detener simulaciones.

### Escenarios de prueba

-   Tractor trabajando en un lote.
-   Cosechadora en transporte.
-   Pulverizadora detenida.
-   Máquina que pierde conectividad.
-   Máquina que vuelve a conectarse y envía datos atrasados.
-   Temperatura por encima del umbral configurado.
-   Nivel de combustible bajo.
-   Mantenimiento próximo.
-   Mensajes duplicados.
-   Mensajes fuera de orden.

El simulador permitirá probar tanto el flujo normal como los errores y
casos límite.

------------------------------------------------------------------------

## 9. API REST inicial

Endpoints propuestos:

  Método   Endpoint                         Función
  -------- -------------------------------- --------------------------
  POST     `/api/auth/login`                Iniciar sesión
  GET      `/api/machines`                  Listar máquinas
  POST     `/api/machines`                  Registrar máquina
  GET      `/api/machines/{id}`             Consultar máquina
  PUT      `/api/machines/{id}`             Modificar máquina
  GET      `/api/machines/{id}/telemetry`   Consultar mediciones
  GET      `/api/machines/{id}/location`    Última ubicación
  GET      `/api/fleet/overview`            Resumen de flota
  GET      `/api/alerts`                    Consultar alertas
  PATCH    `/api/alerts/{id}/resolve`       Resolver alerta
  GET      `/api/maintenance`               Consultar mantenimientos
  POST     `/api/maintenance`               Registrar mantenimiento
  GET      `/api/work-orders`               Consultar trabajos
  POST     `/api/work-orders`               Crear orden de trabajo
  GET      `/api/analytics/fuel`            Analizar consumo
  GET      `/api/analytics/utilization`     Analizar utilización

Los endpoints definitivos deberán incluir paginación, filtros,
validaciones, manejo consistente de errores y autorización por
organización.

La entrada de telemetría tendrá autenticación propia de dispositivos o
credenciales de simulación, separada de la autenticación de usuarios.

------------------------------------------------------------------------

## 10. Requisitos no funcionales

  -----------------------------------------------------------------------
  Requisito                           Comportamiento esperado
  ----------------------------------- -----------------------------------
  Seguridad                           JWT y permisos por organización

  Disponibilidad de dispositivos      Detectar falta de comunicación

  Datos duplicados                    Evitar procesar dos veces un evento

  Datos atrasados                     Aceptar mediciones fuera de orden

  Validación                          Rechazar o marcar valores
                                      imposibles

  Rendimiento                         Consultar historiales sin bloquear
                                      el sistema

  Auditoría                           Registrar modificaciones
                                      importantes

  Escalabilidad                       Separar recepción de telemetría de
                                      consultas

  Integridad                          Mantener consistencia entre
                                      máquinas, dispositivos y
                                      organizaciones
  -----------------------------------------------------------------------

### Caso importante: pérdida de conectividad

Si una máquina deja de enviar datos durante 30 minutos, Agrometry no
debe mostrarla automáticamente como detenida.

Debe mostrarla como **sin comunicación**, conservar su último estado
conocido y mostrar cuándo se recibió la última medición.

Deben diferenciarse:

-   Última posición conocida.
-   Última medición recibida.
-   Estado de conectividad.
-   Último estado operativo estimado.

### Otros aspectos técnicos

-   Validar unidades y rangos.
-   Utilizar timestamps en UTC.
-   Considerar tolerancia a mensajes repetidos.
-   Procesar mensajes fuera de orden.
-   Registrar errores de procesamiento.
-   Proteger credenciales y secretos.
-   Aplicar límites de acceso y paginación.
-   Evitar exponer información entre organizaciones.

------------------------------------------------------------------------

## 11. Roadmap de desarrollo

El desarrollo se dividirá en etapas. La prioridad es completar y probar
el núcleo antes de sumar nuevas funcionalidades.

### Etapa 1 -- Fundamentos y administración

-   Crear proyecto Spring Boot.
-   Configurar PostgreSQL.
-   Definir arquitectura modular.
-   Crear entidades principales.
-   Implementar autenticación JWT.
-   Implementar organizaciones y roles.
-   Desarrollar CRUD de máquinas.
-   Desarrollar CRUD de operadores.
-   Desarrollar establecimientos y lotes.

**Resultado esperado:** sistema de administración funcional y seguro.

### Etapa 2 -- Motor de telemetría

-   Crear simulador Python.
-   Configurar Mosquitto.
-   Implementar comunicación MQTT.
-   Recibir y validar mediciones.
-   Persistir eventos y mediciones.
-   Detectar duplicados.
-   Gestionar datos atrasados.
-   Calcular estados de maquinaria.

**Resultado esperado:** máquinas simuladas que envían datos y un backend
capaz de procesarlos.

### Etapa 3 -- Monitoreo y dashboard

-   Crear frontend React.
-   Implementar resumen de flota.
-   Mostrar ubicaciones GPS.
-   Mostrar recorridos históricos.
-   Incorporar gráficos de variables.
-   Actualizar datos en tiempo real.
-   Agregar filtros.

**Resultado esperado:** plataforma visual de monitoreo funcional.

### Etapa 4 -- Alertas y mantenimiento

-   Crear motor de reglas.
-   Configurar alertas.
-   Implementar diagnósticos.
-   Crear planes de mantenimiento.
-   Registrar servicios.
-   Mostrar mantenimientos próximos y vencidos.

**Resultado esperado:** sistema que detecta eventos y ayuda a
administrar el mantenimiento.

### Etapa 5 -- Gestión de operaciones

-   Crear órdenes de trabajo.
-   Asignar máquinas.
-   Asignar operadores.
-   Asociar establecimientos y lotes.
-   Registrar avance.
-   Consultar historial de operaciones.

**Resultado esperado:** gestión de actividades agrícolas y trazabilidad
de trabajos.

### Etapa 6 -- Analítica y optimización

-   Calcular consumo por máquina.
-   Calcular horas productivas.
-   Analizar tiempo en ralentí.
-   Comparar rendimiento.
-   Generar reportes.
-   Exportar PDF y Excel.

**Resultado esperado:** información útil para comparar y tomar
decisiones.

### Etapa 7 -- Profesionalización e integración de hardware

-   Docker Compose.
-   Tests unitarios.
-   Tests de integración.
-   CI/CD con GitHub Actions.
-   Documentación técnica.
-   Despliegue.
-   Integración futura con ESP32.

**Resultado esperado:** proyecto reproducible, documentado y presentable
en un portfolio profesional.

------------------------------------------------------------------------

## 12. Funcionalidades fuera del alcance inicial

Se dejan explícitamente para futuras versiones:

-   Control remoto del motor o maquinaria.
-   Piloto automático.
-   Lectura directa de CAN Bus.
-   Integración real con equipos de fabricantes.
-   Inteligencia artificial predictiva.
-   Aplicación móvil nativa.
-   Integraciones comerciales externas.
-   Implementación completa de ISOBUS.

Estas funcionalidades aumentan la complejidad y no son necesarias para
demostrar las competencias principales del proyecto.

------------------------------------------------------------------------

## 13. Qué debe demostrar Agrometry en el portfolio

  Competencia              Evidencia dentro del proyecto
  ------------------------ --------------------------------------
  Java                     Servicios, lógica y procesamiento
  Spring Boot              API REST y seguridad
  SQL                      Relaciones, consultas y agregaciones
  Sistemas de mensajería   MQTT y recepción de eventos
  Geolocalización          GPS, mapas y geocercas
  Procesamiento de datos   Historiales y estadísticas
  React                    Dashboard interactivo
  Testing                  Pruebas unitarias y de integración
  DevOps                   Docker y CI/CD
  Diseño de software       Modularidad y reglas de negocio

### Evidencias que deberían publicarse en GitHub

-   README con descripción y arquitectura.
-   Diagrama de entidades.
-   Diagrama de arquitectura.
-   Instrucciones para ejecutar el proyecto.
-   Docker Compose.
-   Colección de ejemplos de API.
-   Documentación OpenAPI.
-   Tests automatizados.
-   Capturas del dashboard.
-   Video corto de demostración.
-   Datos de ejemplo y escenarios del simulador.
-   Decisiones técnicas documentadas.

### Preguntas técnicas que el proyecto debería permitir responder

-   ¿Por qué se eligió MQTT para telemetría?
-   ¿Cómo se evita procesar dos veces el mismo evento?
-   ¿Cómo se manejan mediciones atrasadas?
-   ¿Cómo se detecta que una máquina perdió conectividad?
-   ¿Cómo se garantiza el aislamiento entre organizaciones?
-   ¿Cómo se calculan las horas productivas?
-   ¿Cómo se almacenan y consultan grandes historiales?
-   ¿Cómo se evita que una alerta se genere repetidamente por la misma
    condición?

------------------------------------------------------------------------

## 14. Decisiones iniciales recomendadas

Para mantener el proyecto enfocado y realizable:

  Decisión            Propuesta
  ------------------- -----------------------------------
  Nombre              Agrometry
  Tipo                Plataforma web AgTech
  Cliente inicial     Contratistas rurales
  Alcance             Completo, desarrollado por etapas
  Arquitectura        Monolito modular
  Backend             Java + Spring Boot
  Frontend            React + Vite
  Base de datos       PostgreSQL
  Datos geográficos   PostGIS en etapa avanzada
  Telemetría          MQTT
  Broker              Mosquitto
  Simulación          Python
  Hardware            ESP32 en una etapa posterior
  Despliegue          Docker
  Seguridad           Spring Security + JWT

------------------------------------------------------------------------

## 15. Criterios para considerar terminado el proyecto

Agrometry no debería considerarse terminado simplemente porque se pueda
iniciar sesión y ver un dashboard.

La versión de portfolio debería permitir demostrar, como mínimo:

1.  Crear una organización y sus usuarios.
2.  Registrar máquinas, operadores, establecimientos y lotes.
3.  Ejecutar el simulador Python.
4.  Recibir telemetría mediante MQTT.
5.  Persistir y consultar mediciones.
6.  Visualizar ubicación e historial de recorridos.
7.  Diferenciar estados operativos y falta de comunicación.
8.  Generar y resolver alertas.
9.  Registrar mantenimientos.
10. Crear y seguir órdenes de trabajo.
11. Consultar indicadores de consumo y utilización.
12. Ejecutar el sistema mediante Docker Compose.
13. Ejecutar tests automatizados.
14. Consultar documentación de la API.

------------------------------------------------------------------------

## 16. Visión final

**Agrometry** será una plataforma de gestión y telemetría de maquinaria
agrícola que permita a contratistas rurales centralizar la información
de su flota, monitorear el funcionamiento de los equipos, analizar su
rendimiento, administrar mantenimiento y realizar seguimiento de
operaciones agrícolas.

La propuesta combina desarrollo backend, bases de datos, mensajería,
geolocalización, procesamiento de datos y desarrollo frontend.

La primera versión utilizará datos simulados para validar el sistema. La
incorporación de ESP32 y sensores físicos será una evolución posterior,
una vez que la plataforma de software esté funcionando.

**Principio de desarrollo:** priorizar un núcleo funcional, seguro,
probado y documentado antes de incorporar características avanzadas.
Tres módulos terminados e integrados aportan más valor que una gran
cantidad de funcionalidades incompletas.

------------------------------------------------------------------------

## 17. Referencias para continuar la investigación

Las siguientes referencias sirven como punto de partida para estudiar
productos, estándares y tecnologías:

### Plataformas y productos

-   [John Deere Operations Center](https://operationscenter.deere.com/)
-   [New Holland](https://www.newholland.com/)
-   [CLAAS connect](https://connect.claas.com/)
-   [Acronex](https://www.acronex.com/)
-   [SIMA](https://www.sima.ag/)
-   [Auravant](https://www.auravant.com/)

### Estándares

-   [ISO -- International Organization for
    Standardization](https://www.iso.org/)
-   ISO 11783 -- ISOBUS.
-   ISO/TS 15143-3 -- Intercambio de datos telemáticos para maquinaria
    móvil.

### Tecnologías

-   [Spring Boot](https://spring.io/projects/spring-boot)
-   [React](https://react.dev/)
-   [PostgreSQL](https://www.postgresql.org/)
-   [PostGIS](https://postgis.net/)
-   [Eclipse Mosquitto](https://mosquitto.org/)
-   [MQTT](https://mqtt.org/)
-   [Leaflet](https://leafletjs.com/)
-   [Docker](https://www.docker.com/)
-   [OpenAPI Specification](https://spec.openapis.org/oas/latest.html)

> **Nota:** las funcionalidades de plataformas comerciales y la
> disponibilidad de datos dependen de sus productos, versiones, modelos
> de maquinaria, hardware y servicios contratados. Los ejemplos
> numéricos de este documento son ilustrativos. Antes de implementar
> cálculos o alertas para uso operativo real, deben validarse con
> documentación técnica y profesionales del sector.
