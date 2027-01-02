import { localDate } from './timeRange'

const DAY_MS = 86_400_000
export const MAX_PERIOD_DAYS = 31

export const PERIOD_PRESETS = { '7d': 7, '30d': 30 } as const

export type PeriodPreset = keyof typeof PERIOD_PRESETS

/** Ambos días incluidos, como "2026-12-30". */
export interface ReportPeriod {
  /** null si se eligieron las fechas. */
  preset: PeriodPreset | null
  from: string
  to: string
}

/** La URL puede traer cualquier cosa: si no se entiende, se usa el período inicial. */
export function parsePeriod(params: URLSearchParams, now: number): ReportPeriod {
  const from = params.get('desde') ?? ''
  const to = params.get('hasta') ?? ''
  if (periodError(from, to, now) === null) {
    return { preset: null, from, to }
  }
  return presetPeriod(params.get('periodo') === '30d' ? '30d' : '7d', now)
}

export function periodError(from: string, to: string, now: number): string | null {
  if (!isDate(from) || !isDate(to)) return 'Completá las dos fechas'
  if (from > to) return 'La fecha inicial no puede ser posterior a la final'
  if (to > localDate(now)) return 'La fecha final no puede ser posterior a hoy'
  if ((Date.parse(to) - Date.parse(from)) / DAY_MS >= MAX_PERIOD_DAYS) {
    return `El período no puede superar los ${MAX_PERIOD_DAYS} días`
  }
  return null
}

/** Cuenta el día de hoy. */
function presetPeriod(preset: PeriodPreset, now: number): ReportPeriod {
  const to = localDate(now)
  const firstDay = Date.parse(to) - (PERIOD_PRESETS[preset] - 1) * DAY_MS
  return { preset, from: new Date(firstDay).toISOString().slice(0, 10), to }
}

const isDate = (value: string) => /^\d{4}-\d{2}-\d{2}$/.test(value) && !Number.isNaN(Date.parse(value))
