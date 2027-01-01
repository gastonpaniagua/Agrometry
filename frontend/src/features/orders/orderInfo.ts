import type { WorkOrder, WorkTask } from '@/api/types'
import { formatHectares } from '@/lib/format'

export const WORK_TASKS: Record<WorkTask, string> = {
  SIEMBRA: 'Siembra',
  PULVERIZACION: 'Pulverización',
  COSECHA: 'Cosecha',
  FERTILIZACION: 'Fertilización',
  LABRANZA: 'Labranza',
  TRANSPORTE: 'Traslado',
}

/** Por ejemplo: "Cosecha de trigo". */
export const orderTitle = ({ task, crop }: WorkOrder) =>
  crop ? `${WORK_TASKS[task]} de ${crop.toLocaleLowerCase('es')}` : WORK_TASKS[task]

export const orderPlace = ({ fieldName, establishmentName }: WorkOrder) =>
  [fieldName, establishmentName].filter(Boolean).join(', ')

export function describeProgress(order: WorkOrder): string {
  const { task, targetHectares, estimatedHectares, progressUpdatedAt } = order
  if (task === 'TRANSPORTE') return 'Sin superficie, es un traslado'
  if (estimatedHectares !== null && targetHectares !== null) {
    return `${formatHectares(estimatedHectares)} de ${formatHectares(targetHectares)} ha estimadas`
  }
  return progressUpdatedAt ? 'Sin hectáreas: falta el ancho de labor de la máquina' : 'Calculando las hectáreas…'
}

export function describeFinishedArea({ task, estimatedHectares, progressUpdatedAt }: WorkOrder): string {
  if (task === 'TRANSPORTE') return 'No aplica'
  if (estimatedHectares !== null) return `${formatHectares(estimatedHectares)} ha`
  return progressUpdatedAt ? 'Falta el ancho de labor' : 'Calculando…'
}
