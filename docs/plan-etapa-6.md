# Plan de la etapa 6: órdenes de trabajo y reportes

La parte A cubre el backend de órdenes; la parte B, su pantalla y la demo. Los reportes de consumo y ralentí se planifican después.

## Parte A: backend de órdenes (hecha)

- Migración V8: `work_orders` y `work_sessions`.
- Estados `PENDIENTE`, `EN_CURSO`, `PAUSADA`, `TERMINADA` y `CANCELADA`. Solo se editan las pendientes.
- Sesiones: iniciar o reanudar abre una; pausar, terminar o cancelar la cierra.
- Hectáreas estimadas con PostGIS, recalculadas por una tarea `@Scheduled` cada minuto si hay datos nuevos.
- `GET` y `POST` en `/api/work-orders`, `PUT /{id}` y `POST` en `/{id}/start`, `/pause`, `/finish` y `/cancel`.

## Parte B: pantalla y demo (pendiente)

- Página `/ordenes`, también en celular: en curso con su avance, pendientes, terminadas y formulario de alta.
- Datos de demo en los tres grupos, con recorridos históricos generados.

## Decisiones

- **Superficie cubierta, no distancia por ancho:** el recorrido en estado `TRABAJANDO` se ensancha al ancho de labor y se recorta con el lote. Una superposición cuenta una sola vez y el avance no supera el 100 %.
- **Recalcular desde cero:** un dato atrasado queda en su lugar del recorrido sin un tratamiento especial. Una orden terminada se recalcula durante 7 días.
- **Cortes de señal:** no se unen puntos separados por más de 1 minuto.
- **Recorrido por trozos:** se ensancha de a 400 puntos y después se une. Con 5 días de datos (86.400 puntos), el cálculo bajó de 7 s a cerca de 1 s con la misma superficie.
- **Ancho de labor copiado en la sesión:** editar la máquina no cambia lo ya hecho. Si falta, no se informan hectáreas; si se carga durante una pausa, al reanudar vale también para lo anterior.
- **Una máquina por orden y una orden por máquina a la vez:** lo segundo lo garantiza un índice único parcial.
- **Inicio manual:** entrar al lote no inicia la orden, para no confundir un traslado con trabajo.
- **Permisos:** consultan todos. Administrador y gerente gestionan todo. El operador inicia, pausa y termina solo las órdenes de la ficha vinculada a su usuario.

## Tests

1. Una orden se inicia, pausa, reanuda y termina; un cambio inválido devuelve 409.
2. Un recorrido conocido da las hectáreas esperadas, y repetir una pasada no las aumenta.
3. No suma lo hecho fuera del lote, fuera de la sesión, en transporte ni durante un corte.
4. Un dato atrasado suma a su sesión aunque la orden esté terminada, y un duplicado no cambia nada.
5. Sin ancho de labor no se informan hectáreas ni avance.
6. Una máquina no puede trabajar en dos órdenes, ni aunque se inicien al mismo tiempo.
7. Los recursos de otra organización devuelven 404, y un operador recibe 403 al crear una orden u operar una ajena.

## Fuera de estas partes

Consumo, L/ha, horas en ralentí, varias máquinas en una orden y órdenes que dependen de otra.
