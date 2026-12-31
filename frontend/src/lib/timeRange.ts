const HOUR_MS = 3_600_000
const MAX_RANGE_MS = 24 * HOUR_MS

export const PRESETS = { '1h': 1, '6h': 6, '24h': 24 } as const

type Preset = keyof typeof PRESETS

/** Un período reciente o un día completo en hora local, como "2026-12-30". */
export type TimeRange = Preset | (string & {})

export const DEFAULT_RANGE: TimeRange = '1h'

export const isPreset = (range: TimeRange): range is Preset => Object.hasOwn(PRESETS, range)

/** El valor llega desde la URL, así que puede ser cualquier cosa. */
export function parseRange(value: string | null): TimeRange {
  if (!value) return DEFAULT_RANGE
  const validDate = /^\d{4}-\d{2}-\d{2}$/.test(value) && !Number.isNaN(startOfDay(value))
  return isPreset(value) || validDate ? value : DEFAULT_RANGE
}

export function toInterval(range: TimeRange, now: number): { from: Date; to: Date } {
  if (isPreset(range)) {
    return { from: new Date(now - PRESETS[range] * HOUR_MS), to: new Date(now) }
  }
  const from = startOfDay(range)
  return { from: new Date(from), to: new Date(from + MAX_RANGE_MS) }
}

export const isLive = (range: TimeRange, now: number) => toInterval(range, now).to.getTime() >= now

export function localDate(timestamp: number): string {
  const date = new Date(timestamp)
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

// Sin la hora, JavaScript interpretaría la fecha en UTC y no en hora local.
const startOfDay = (date: string) => Date.parse(`${date}T00:00:00`)
