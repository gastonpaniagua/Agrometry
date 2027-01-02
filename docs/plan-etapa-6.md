# Plan de la etapa 6: órdenes de trabajo y reportes

La parte A cubre el backend de órdenes; la parte B, su pantalla y la demo. Las partes C y D son los reportes de consumo y ralentí, y la parte E los exporta a CSV.

## Parte A: backend de órdenes (hecha)

- Migración V8: `work_orders` y `work_sessions`.
- Estados `PENDIENTE`, `EN_CURSO`, `PAUSADA`, `TERMINADA` y `CANCELADA`. Solo se editan las pendientes.
- Sesiones: iniciar o reanudar abre una; pausar, terminar o cancelar la cierra.
- Hectáreas estimadas con PostGIS, recalculadas por una tarea `@Scheduled` cada minuto si hay datos nuevos.
- `GET` y `POST` en `/api/work-orders`, `PUT /{id}` y `POST` en `/{id}/start`, `/pause`, `/finish` y `/cancel`.

## Parte B: pantalla y demo (hecha)

- Página `/ordenes`: en curso con su avance, pendientes y terminadas. En celular, las tablas pasan a ser fichas.
- Formulario para crear y para editar las pendientes. Propone el cultivo del lote y el operador de la máquina.
- Acciones según el rol. Terminar y cancelar piden confirmación. Las canceladas no se listan.
- Datos de demo en los tres grupos, con recorridos históricos generados. También se agregan a una demo ya creada.

## Parte C: backend de reportes (hecha)

- `GET /api/analytics/usage`: horas por estado, combustible, hectáreas y L/ha por máquina, y los totales de la flota.
- Migración V9: hectáreas de cada orden por día. Las órdenes ya calculadas se procesan una vez más para completarlas.
- Migración V10: resumen diario por máquina y orden, que una tarea `@Scheduled` actualiza cada minuto.
- La zona horaria pasa de `maintenance` a `common`, en `agrometry.time.zone`.

## Parte D: pantalla de reportes y demo (hecha)

- Página `/reportes`: resumen, barras por máquina y tabla de consumo. En celular, la tabla pasa a fichas.
- Últimos 7 días, últimos 30 o fechas a elección, hasta 31 días. El período queda en la URL.
- Consumo y RPM en el recorrido histórico de la demo, con la fórmula del simulador. Ralentí 20 minutos antes y 25 después de cada jornada, fuera de las sesiones.
- Una demo ya creada se completa una sola vez, sin tocar los datos del simulador. Pone `usage_refresh.last_event_id` en 0, porque el resumen solo mira eventos nuevos.

## Parte E: exportar a CSV (hecha)

- Botón "Exportar CSV" en `/reportes`, solo si hay actividad en el período. El nombre del archivo incluye las fechas.
- Una fila por máquina, con horas por estado, litros, hectáreas, L/ha y observaciones. Sin fila de total, para que no se sume dos veces.
- Punto y coma, coma decimal y UTF-8 con BOM, para abrirlo directamente en Excel en español.

## Decisiones

- **Superficie cubierta, no distancia por ancho:** el recorrido en estado `TRABAJANDO` se ensancha al ancho de labor y se recorta con el lote. Una superposición cuenta una sola vez y el avance no supera el 100 %.
- **Recalcular desde cero:** un dato atrasado queda en su lugar del recorrido sin un tratamiento especial. Una orden terminada se recalcula durante 7 días.
- **Cortes de señal:** no se unen puntos separados por más de 1 minuto.
- **Recorrido por trozos:** se ensancha de a 400 puntos y después se une. Con 5 días de datos (86.400 puntos), el cálculo bajó de 7 s a cerca de 1 s con la misma superficie.
- **Ancho de labor copiado en la sesión:** editar la máquina no cambia lo ya hecho. Si falta, no se informan hectáreas; si se carga durante una pausa, al reanudar vale también para lo anterior.
- **Una máquina por orden y una orden por máquina a la vez:** lo segundo lo garantiza un índice único parcial.
- **Inicio manual:** entrar al lote no inicia la orden, para no confundir un traslado con trabajo.
- **Avance sobre la silueta del lote:** se pinta una parte igual al porcentaje. Muestra cuánto se hizo y no por dónde, porque la API no devuelve la figura recorrida.
- **Demo con el cálculo real:** se guarda telemetría histórica y las hectáreas salen de la misma consulta que usa la aplicación. Es anterior a los datos del simulador, para no mezclar dos recorridos.
- **Hectáreas por día:** lo que se superpone entre días se reparte en proporción, así la suma coincide con el total de la orden.
- **Mismo corte para litros y hectáreas:** ninguno cuenta los tramos de más de 1 minuto sin datos.
- **L/ha solo con órdenes:** lo trabajado sin una orden suma horas y litros, pero no tiene superficie conocida. Las órdenes canceladas tampoco cuentan para hectáreas ni L/ha.
- **Resumen diario en lugar de un índice:** para 30 días de tres máquinas, la consulta directa tardaba 8 s y con un índice de 154 MB, 5 s. Con el resumen tarda menos de 10 ms.
- **Resumen por id de evento:** los ids siguen el orden de llegada, así que un dato atrasado también marca su día para recalcular.
- **Motivos en lugar de ceros:** sin ancho de labor o sin medición de consumo, la pantalla dice qué falta. Un cero se leería como un dato real.
- **Barras en HTML:** son tres tramos por máquina; no justifican cargar Recharts en esta pantalla.
- **CSV en el navegador:** el reporte ya llega completo y redondeado a dos decimales. Un endpoint propio solo convendría si otro sistema necesitara el archivo.
- **Celdas vacías con motivo:** un dato que falta no se exporta como cero; la columna de observaciones dice por qué.
- **Fórmulas neutralizadas:** el código de máquina es texto libre. Si empieza con `=`, `+`, `-` o `@`, lleva un apóstrofo adelante para que la planilla no lo ejecute.
- **Permisos:** consultan todos. Administrador y gerente gestionan todo. El operador inicia, pausa y termina solo las órdenes de la ficha vinculada a su usuario.

## Tests

1. Una orden se inicia, pausa, reanuda y termina; un cambio inválido devuelve 409.
2. Un recorrido conocido da las hectáreas esperadas, y repetir una pasada no las aumenta.
3. No suma lo hecho fuera del lote, fuera de la sesión, en transporte ni durante un corte.
4. Un dato atrasado suma a su sesión aunque la orden esté terminada, y un duplicado no cambia nada.
5. Sin ancho de labor no se informan hectáreas ni avance.
6. Una máquina no puede trabajar en dos órdenes, ni aunque se inicien al mismo tiempo.
7. Los recursos de otra organización devuelven 404, y un operador recibe 403 al crear una orden u operar una ajena.

En los reportes:

1. Un recorrido conocido da las horas por estado y los litros esperados.
2. Un corte de señal no suma horas ni litros, y una medición sin estado no cuenta como ralentí.
3. Un dato atrasado suma al día local en que se midió, y un duplicado no cambia nada.
4. Las hectáreas de una orden de dos días se reparten y suman el total, aunque se superpongan.
5. Trabajar sin una orden suma combustible, pero no modifica el L/ha.
6. Sin ancho de labor no hay hectáreas ni L/ha, y sin sensor de consumo los litros no son cero.
7. Otra organización no ve las máquinas ni los totales, y un período inválido devuelve 400.

En el frontend:

1. Una orden en curso muestra su avance y avisa si la máquina no se comunica.
2. Sin ancho de labor no muestra hectáreas ni porcentaje.
3. El alta propone el cultivo del lote y el operador de la máquina, y envía los datos correctos.
4. Terminar pide confirmación antes de enviarse.
5. Un operador solo maneja sus órdenes, y no crea ni cancela.
6. En celular, las pendientes se ven como fichas.
7. La parte pintada del lote corresponde al porcentaje, aunque el lote sea irregular.

En la pantalla de reportes:

1. Muestra el resumen, las barras y la tabla con los datos recibidos.
2. Cambiar el período actualiza la consulta y la URL.
3. Sin ancho de labor o sin sensor de consumo muestra el motivo, nunca un cero.
4. En celular, la tabla se ve como fichas.
5. Un período sin datos y un error muestran mensajes distintos.

En la exportación a CSV:

1. Un reporte completo genera los encabezados y una fila por máquina, con coma decimal y sin separador de miles.
2. Sin ancho de labor o sin sensor de consumo, la celda queda vacía y se informa el motivo.
3. Con medición parcial se informan los litros medidos y se aclara que falta una parte.
4. Un código con punto y coma, comillas o saltos de línea no rompe las columnas.
5. Un código que empieza como fórmula se exporta como texto.
6. El botón descarga los datos en pantalla, con BOM y el período en el nombre, sin otra consulta.
7. No se puede exportar durante la carga, con un error ni sin actividad.

## Fuera de estas partes

Costos, consumo por operador, varias máquinas en una orden y órdenes que dependen de otra.
