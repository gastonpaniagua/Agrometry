import type { MaintenancePlan, MaintenanceStatus } from '@/api/types'
import { formatDate, formatNumber } from '@/lib/format'

interface StatusStyle {
  label: string
  badge: string
  bar: string
}

export const MAINTENANCE_STATUS: Record<MaintenanceStatus, StatusStyle> = {
  VENCIDO: { label: 'Vencido', badge: 'bg-critical-soft text-critical', bar: 'bg-[#c81e1e]' },
  PROXIMO: { label: 'Próximo', badge: 'bg-warning-soft text-warning', bar: 'bg-[#b45309]' },
  AL_DIA: { label: 'Al día', badge: 'bg-success-soft text-success', bar: 'bg-primary' },
}

const days = (count: number) => `${formatNumber(count)} ${count === 1 ? 'día' : 'días'}`

/** Por ejemplo: "cada 250 h o 365 días". */
export function describeInterval({ intervalHours, intervalDays }: MaintenancePlan): string {
  const intervals = [intervalHours && `${formatNumber(intervalHours)} h`, intervalDays && days(intervalDays)]
  return `cada ${intervals.filter(Boolean).join(' o ')}`
}

/** Según el criterio más avanzado: "263 h, se pasó por 13 h" o "Vence el 1/1/27, faltan 17 días". */
export function describeDue({ dueBy, elapsedHours, remainingHours, dueDate, remainingDays }: MaintenancePlan): string {
  if (dueBy === 'HORAS' && elapsedHours !== null && remainingHours !== null) {
    const elapsed = `${formatNumber(elapsedHours)} h`
    if (remainingHours === 0) return `${elapsed}, llegó al límite`
    return remainingHours > 0
      ? `${elapsed}, faltan ${formatNumber(remainingHours)} h`
      : `${elapsed}, se pasó por ${formatNumber(-remainingHours)} h`
  }
  if (dueDate === null || remainingDays === null) return ''
  if (remainingDays === 0) return 'Vence hoy'
  return remainingDays > 0
    ? `Vence el ${formatDate(dueDate)}, ${remainingDays === 1 ? 'falta' : 'faltan'} ${days(remainingDays)}`
    : `Venció el ${formatDate(dueDate)}, hace ${days(-remainingDays)}`
}

/** Por ejemplo: "1 servicio vencido y 2 próximos". */
export function summarize(plans: MaintenancePlan[]): string {
  const count = (status: MaintenanceStatus) => plans.filter((plan) => plan.status === status).length
  const overdue = count('VENCIDO')
  const upcoming = count('PROXIMO')
  if (plans.length === 0) return 'Mantenimiento'
  if (overdue === 0 && upcoming === 0) return 'Todos los servicios están al día'

  const services = (amount: number) => (amount === 1 ? 'servicio' : 'servicios')
  const overdueText = `${overdue} ${services(overdue)} ${overdue === 1 ? 'vencido' : 'vencidos'}`
  const upcomingText = upcoming === 1 ? 'próximo' : 'próximos'
  if (upcoming === 0) return overdueText
  if (overdue === 0) return `${upcoming} ${services(upcoming)} ${upcomingText}`
  return `${overdueText} y ${upcoming} ${upcomingText}`
}
