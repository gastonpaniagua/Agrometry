# Plan de la etapa 4: dashboard

Plan aprobado. La parte A cubre la base del frontend y el mapa en vivo; la parte B, el detalle de cada máquina.

## Parte A: base y mapa en vivo (hecha)

- `frontend/` con React, TypeScript, Vite, Tailwind, shadcn/ui, React Router y TanStack Query.
- Login, rutas protegidas y regreso al login cuando el token deja de ser válido.
- Resumen por estado operativo y conectividad, y mapa con lotes y máquinas.
- Filtros por tipo, estado y conectividad, y selector de establecimiento para centrar el mapa.
- CI propio del frontend.
- Tests 6 y 7.

## Parte B: recorridos y gráficos (hecha)

- `GET /api/machines/{id}/track?from&to`: hasta 2000 puntos con posición, velocidad y estado.
- `GET /api/machines/{id}/telemetry/series?from&to`: promedios por intervalo y temperatura máxima.
- Detalle de la máquina con operador, último estado y última comunicación.
- Recorrido coloreado por estado, con rangos de 1, 6 y 24 horas o una fecha.
- Gráficos de velocidad, RPM, temperatura y combustible. Un sensor ausente se indica; no se muestra como cero.
- Sin migración: `EXPLAIN ANALYZE` confirma que alcanza el índice por máquina y fecha. Con 17.280 eventos en 24 horas, el recorrido tardó 91 ms y la serie 20 ms en local.
- Tests 1 a 5.

## Decisiones

- **Tiempo real:** consulta cada 5 segundos, que se pausa con la pestaña oculta.
- **Token:** en `sessionStorage`.
- **CORS:** no se habilita; en desarrollo, Vite redirige `/api`.
- **Fechas:** viajan en UTC y se muestran en la hora local del navegador.
- **Encuadre del mapa:** cambia solo cuando el usuario elige algo, no con cada actualización.
- **Cierre de sesión:** borra los datos en memoria, para que el siguiente usuario no vea los de otra organización.
- **Cortes en el recorrido:** la línea se interrumpe si pasan más de 5 minutos sin datos. Se detectan antes de reducir los puntos, para no confundirlos con la reducción.
- **Picos de temperatura:** la serie incluye la máxima de cada intervalo, porque el promedio los ocultaría.

## Tests

1. El recorrido sale en orden cronológico, incluso con datos que llegaron atrasados.
2. Un rango con muchos eventos respeta el máximo de puntos.
3. La serie calcula bien promedios y máximo, y conserva los sensores ausentes como `null`.
4. Pedir el recorrido o la serie de una máquina ajena devuelve 404.
5. Un rango invertido o mayor a 24 horas devuelve 400.
6. Un 401 cierra la sesión y lleva al login.
7. Una máquina sin comunicación conserva visible su último estado operativo.

## Fuera de esta etapa

Pantallas de alta y edición, alertas y mantenimiento (etapa 5), hectáreas y consumo (etapa 6), y backend y frontend dentro de Docker Compose.
