const LOCALE = 'es-AR'

const dateTimeFormat = new Intl.DateTimeFormat(LOCALE, { dateStyle: 'short', timeStyle: 'medium', hourCycle: 'h23' })
const timeFormat = new Intl.DateTimeFormat(LOCALE, { timeStyle: 'medium', hourCycle: 'h23' })
const shortTimeFormat = new Intl.DateTimeFormat(LOCALE, { timeStyle: 'short', hourCycle: 'h23' })
const dayTimeFormat = new Intl.DateTimeFormat(LOCALE, {
  day: '2-digit',
  month: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})
// Las fechas sin hora se interpretan en UTC: mostrarlas en hora local las correría un día.
const dateFormat = new Intl.DateTimeFormat(LOCALE, { dateStyle: 'short', timeZone: 'UTC' })
const dayFormat = new Intl.DateTimeFormat(LOCALE, { day: '2-digit', month: '2-digit' })
const weekdayFormat = new Intl.DateTimeFormat(LOCALE, { weekday: 'long', timeZone: 'UTC' })
const monthFormat = new Intl.DateTimeFormat(LOCALE, { month: 'long', timeZone: 'UTC' })
const hectaresFormat = new Intl.NumberFormat(LOCALE, { maximumFractionDigits: 0 })
const relativeFormat = new Intl.RelativeTimeFormat(LOCALE, { numeric: 'always' })
const numberFormat = new Intl.NumberFormat(LOCALE, { maximumFractionDigits: 1 })
const preciseFormat = new Intl.NumberFormat(LOCALE, { maximumFractionDigits: 2 })

export const formatDateTime = (value: string | number) => dateTimeFormat.format(new Date(value))

/** Para fechas sin hora, como "2026-12-30". */
export const formatDate = (value: string) => dateFormat.format(new Date(value))

/** "Del martes 8 al lunes 14 de diciembre de 2026", a partir de fechas sin hora. */
export function formatPeriod(from: string, to: string): string {
  const first = new Date(from)
  const last = new Date(to)
  const day = (date: Date) => `${weekdayFormat.format(date)} ${date.getUTCDate()}`
  const month = (date: Date) => ` de ${monthFormat.format(date)}`
  const year = (date: Date) => ` de ${date.getUTCFullYear()}`
  const end = day(last) + month(last) + year(last)
  if (from === to) return `El ${end}`

  const sameYear = first.getUTCFullYear() === last.getUTCFullYear()
  const sameMonth = sameYear && first.getUTCMonth() === last.getUTCMonth()
  return `Del ${day(first)}${sameMonth ? '' : month(first)}${sameYear ? '' : year(first)} al ${end}`
}

/** "14/12", en hora local. */
export const formatDay = (value: string) => dayFormat.format(new Date(value))

export const formatTime = (timestamp: number) => timeFormat.format(timestamp)

export const formatShortTime = (timestamp: number) => shortTimeFormat.format(timestamp)

/** Sin año ni segundos, para tablas y tarjetas. */
export const formatDayTime = (value: string) => dayTimeFormat.format(new Date(value))

/** "las 14:21" si fue hoy; si no, "el 14/12, 17:40". */
export function formatMoment(value: string, now: number): string {
  const date = new Date(value)
  const isToday = date.toDateString() === new Date(now).toDateString()
  return isToday ? `las ${shortTimeFormat.format(date)}` : `el ${dayTimeFormat.format(date)}`
}

export function formatDuration(from: string, to: string): string {
  const seconds = Math.max(0, Math.round((Date.parse(to) - Date.parse(from)) / 1000))
  if (seconds < 60) return `${seconds} s`
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes} min`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return minutes % 60 ? `${hours} h ${minutes % 60} min` : `${hours} h`
  return hours % 24 ? `${Math.floor(hours / 24)} d ${hours % 24} h` : `${hours / 24} d`
}

export const formatNumber = (value: number) => numberFormat.format(value)

/** Sin decimales: es una estimación. */
export const formatHectares = (value: number) => hectaresFormat.format(value)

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
