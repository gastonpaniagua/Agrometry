import type { SeriesPoint } from '@/api/types'

const MAX_GAP_MS = 5 * 60_000

export interface ChartRow extends Omit<SeriesPoint, 'start'> {
  time: number
}

/** Agrega una fila vacía donde faltan datos, para que el gráfico corte la línea igual que el mapa. */
export function chartRows(points: SeriesPoint[]): ChartRow[] {
  const rows: ChartRow[] = []
  for (const { start, ...values } of points) {
    const time = Date.parse(start)
    const previous = rows.at(-1)
    if (previous && time - previous.time > MAX_GAP_MS) {
      rows.push({
        time: previous.time + 1,
        speedKmh: null,
        engineRpm: null,
        engineTemperatureC: null,
        maxEngineTemperatureC: null,
        fuelLevelPct: null,
      })
    }
    rows.push({ time, ...values })
  }
  return rows
}

/** Marcas en horas redondas, entre 4 y 7 según el período. */
export function timeTicks(from: number, to: number): number[] {
  const minutes = (to - from) / 60_000
  const stepMs = (minutes <= 60 ? 10 : minutes <= 360 ? 60 : 240) * 60_000
  const offset = new Date(from).getTimezoneOffset() * 60_000
  const ticks: number[] = []
  for (let tick = Math.ceil((from - offset) / stepMs) * stepMs + offset; tick <= to; tick += stepMs) {
    ticks.push(tick)
  }
  return ticks
}
