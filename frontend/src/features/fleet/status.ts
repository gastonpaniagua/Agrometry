import type { MachineStatus, MachineType, OperationalStatus } from '@/api/types'
import { formatNumber } from '@/lib/format'

export const STATUS_INFO: Record<OperationalStatus, { label: string; letter: string; color: string }> = {
  TRABAJANDO: { label: 'Trabajando', letter: 'T', color: '#15803d' },
  EN_TRANSPORTE: { label: 'En transporte', letter: 'E', color: '#1d4ed8' },
  RALENTI: { label: 'Ralentí', letter: 'R', color: '#b45309' },
  DETENIDA: { label: 'Detenida', letter: 'D', color: '#475569' },
}

export const UNKNOWN_STATUS = { label: 'Sin estado', letter: '?', color: '#71717a' }

export const STATUSES = Object.keys(STATUS_INFO) as OperationalStatus[]

export const statusInfo = (status: OperationalStatus | null) => (status ? STATUS_INFO[status] : UNKNOWN_STATUS)

export const CONNECTION_LABELS = {
  EN_LINEA: 'En línea',
  SIN_COMUNICACION: 'Sin comunicación',
  NUNCA: 'Nunca se conectó',
} as const

export type Connection = keyof typeof CONNECTION_LABELS

export const connectionOf = (machine: MachineStatus): Connection => machine.connectivity ?? 'NUNCA'

export const MACHINE_TYPE_LABELS: Record<MachineType, string> = {
  TRACTOR: 'Tractor',
  HARVESTER: 'Cosechadora',
  SPRAYER: 'Pulverizadora',
  SEEDER: 'Sembradora',
  GRAIN_CART: 'Tolva',
  TRUCK: 'Camión',
  OTHER: 'Otra',
}

export const reading = (value: number | null | undefined, unit: string) =>
  value == null ? 'Sin dato' : `${formatNumber(value)} ${unit}`

/** Velocidad y temperatura cambian todo el tiempo: sin señal, el último valor no describe el presente. */
export const liveReading = (machine: MachineStatus, value: number | null | undefined, unit: string) =>
  reading(machine.connectivity === 'EN_LINEA' ? value : null, unit)
