import type { Alert, AlertCondition, AlertSeverity, AlertType } from '@/api/types'
import { formatMoment, formatPrecise } from '@/lib/format'

interface AlertInfo {
  label: string
  unit: string
  /** Para qué sirve la regla. */
  purpose: string
  /** Texto corto que se completa con el límite. */
  problem: string
}

export const ALERT_INFO: Record<AlertType, AlertInfo> = {
  TEMPERATURA_MOTOR: {
    label: 'Temperatura de motor alta',
    unit: '°C',
    purpose: 'Avisa si el motor se recalienta.',
    problem: 'Motor a más de',
  },
  COMBUSTIBLE_BAJO: {
    label: 'Combustible bajo',
    unit: '%',
    purpose: 'Avisa antes de que haya que parar.',
    problem: 'Combustible por debajo de',
  },
  PRESION_ACEITE: {
    label: 'Presión de aceite baja',
    unit: 'bar',
    purpose: 'Solo con el motor encendido.',
    problem: 'Presión de aceite por debajo de',
  },
  TENSION_BATERIA: {
    label: 'Tensión de batería baja',
    unit: 'V',
    purpose: 'Solo con el motor encendido.',
    problem: 'Batería por debajo de',
  },
  SIN_COMUNICACION: {
    label: 'Sin comunicación',
    unit: '',
    purpose: 'La máquina conserva su último estado y ubicación.',
    problem: 'Sin comunicación',
  },
  MANTENIMIENTO: {
    label: 'Mantenimiento',
    unit: '',
    purpose: 'Avisa cuando se acerca o vence un servicio.',
    problem: 'Mantenimiento',
  },
}

export const SEVERITY_LABELS: Record<AlertSeverity, string> = {
  ADVERTENCIA: 'Advertencia',
  CRITICA: 'Crítica',
}

export const SEVERITY_CLASSES: Record<AlertSeverity, string> = {
  ADVERTENCIA: 'bg-warning-soft text-warning',
  CRITICA: 'bg-critical-soft text-critical',
}

/** Para el mapa, donde la severidad aparece sin el contexto de una alerta. */
export const ALERT_SEVERITY_LABELS: Record<AlertSeverity, string> = {
  ADVERTENCIA: 'Alerta de advertencia',
  CRITICA: 'Alerta crítica',
}

export const CONDITION_LABELS: Record<AlertCondition, string> = {
  MAYOR_QUE: 'Más de',
  MENOR_QUE: 'Menos de',
}

/** En mantenimiento, la severidad indica si el servicio ya venció. */
export function alertLabel({ type, severity }: Alert): string {
  if (type !== 'MANTENIMIENTO') return ALERT_INFO[type].label
  return severity === 'CRITICA' ? 'Servicio vencido' : 'Servicio próximo'
}

/** Igual que `alertLabel`, pero dice de qué servicio se trata. */
export const alertTitle = (alert: Alert) =>
  alert.maintenancePlanName ? `${alertLabel(alert)}: ${alert.maintenancePlanName}` : alertLabel(alert)

/** La falta de comunicación ya se muestra con la conectividad. */
export const machineAlerts = (alerts: Alert[]) => alerts.filter(({ type }) => type !== 'SIN_COMUNICACION')

export function worstSeverity(alerts: Alert[]): AlertSeverity | null {
  if (alerts.length === 0) return null
  return alerts.some(({ severity }) => severity === 'CRITICA') ? 'CRITICA' : 'ADVERTENCIA'
}

export const bySeverity = (a: Alert, b: Alert) => Number(b.severity === 'CRITICA') - Number(a.severity === 'CRITICA')

export const formatAlertValue = (type: AlertType, value: number) =>
  `${formatPrecise(value)} ${ALERT_INFO[type].unit}`

/** Por ejemplo: "Motor a más de 105 °C desde las 14:21". */
export function describeProblem(alert: Alert, now: number): string {
  const { type, threshold, startedAt } = alert
  if (type === 'MANTENIMIENTO') return alertTitle(alert)
  const { problem } = ALERT_INFO[type]
  const limit = threshold === null ? '' : ` ${formatAlertValue(type, threshold)}`
  return `${problem}${limit} desde ${formatMoment(startedAt, now)}`
}
