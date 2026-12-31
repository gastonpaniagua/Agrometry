const LOCALE = 'es-AR'

const dateTimeFormat = new Intl.DateTimeFormat(LOCALE, { dateStyle: 'short', timeStyle: 'medium', hourCycle: 'h23' })
const timeFormat = new Intl.DateTimeFormat(LOCALE, { timeStyle: 'medium', hourCycle: 'h23' })
const shortTimeFormat = new Intl.DateTimeFormat(LOCALE, { timeStyle: 'short', hourCycle: 'h23' })
const relativeFormat = new Intl.RelativeTimeFormat(LOCALE, { numeric: 'always' })
const numberFormat = new Intl.NumberFormat(LOCALE, { maximumFractionDigits: 1 })
const preciseFormat = new Intl.NumberFormat(LOCALE, { maximumFractionDigits: 2 })

export const formatDateTime = (value: string | number) => dateTimeFormat.format(new Date(value))

export const formatTime = (timestamp: number) => timeFormat.format(timestamp)

export const formatShortTime = (timestamp: number) => shortTimeFormat.format(timestamp)

export const formatNumber = (value: number) => numberFormat.format(value)

/** Para umbrales y valores de alertas, que admiten dos decimales. */
export const formatPrecise = (value: number) => preciseFormat.format(value)

export function formatElapsed(since: string, now: number): string {
  const seconds = Math.floor((now - Date.parse(since)) / 1000)
  // Incluye los valores negativos, que aparecen si el reloj del navegador atrasa.
  if (seconds < 5) return 'recién'
  if (seconds < 60) return relativeFormat.format(-seconds, 'second')
  if (seconds < 3600) return relativeFormat.format(-Math.floor(seconds / 60), 'minute')
  if (seconds < 86_400) return relativeFormat.format(-Math.floor(seconds / 3600), 'hour')
  return relativeFormat.format(-Math.floor(seconds / 86_400), 'day')
}
