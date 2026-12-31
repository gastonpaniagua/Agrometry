import type { Alert, AlertCondition, AlertSeverity, AlertType } from '@/api/types'
import { formatPrecise } from '@/lib/format'

export const ALERT_INFO: Record<AlertType, { label: string; unit: string }> = {
  TEMPERATURA_MOTOR: { label: 'Temperatura de motor alta', unit: '°C' },
  COMBUSTIBLE_BAJO: { label: 'Combustible bajo', unit: '%' },
  PRESION_ACEITE: { label: 'Presión de aceite baja', unit: 'bar' },
  TENSION_BATERIA: { label: 'Tensión de batería baja', unit: 'V' },
  SIN_COMUNICACION: { label: 'Sin comunicación', unit: '' },
}

export const SEVERITY_LABELS: Record<AlertSeverity, string> = {
  ADVERTENCIA: 'Advertencia',
  CRITICA: 'Crítica',
}

export const CONDITION_LABELS: Record<AlertCondition, string> = {
  MAYOR_QUE: 'Mayor que',
  MENOR_QUE: 'Menor que',
}

/** Devuelve null en las alertas que no dependen de un sensor. */
export function describeValue({ type, condition, threshold, extremeValue }: Alert): string | null {
  if (!condition || threshold === null || extremeValue === null) return null
  const { unit } = ALERT_INFO[type]
  const extreme = condition === 'MAYOR_QUE' ? 'Máximo' : 'Mínimo'
  return `${extreme}: ${formatPrecise(extremeValue)} ${unit} (límite: ${formatPrecise(threshold)} ${unit})`
}
