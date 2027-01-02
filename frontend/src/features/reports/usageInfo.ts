import type { EngineUsage, MachineUsage } from '@/api/types'
import { formatHectares, formatNumber } from '@/lib/format'

/** Desde 10 alcanza con enteros; por debajo, sin decimales se perdería buena parte del dato. */
const formatAmount = (value: number) => (value >= 10 ? formatHectares(value) : formatNumber(value))

export const formatHours = (hours: number) => `${formatAmount(hours)} h`

export const formatLiters = (liters: number) => `${formatAmount(liters)} L`

export const engineShare = (hours: number, { engineHours }: EngineUsage) =>
  engineHours > 0 ? `${Math.round((hours / engineHours) * 100)} %` : null

export function describeIdle(usage: EngineUsage): string {
  return engineShare(usage.idleHours, usage) ?? 'Sin actividad'
}

export function describeFuel({ engineHours, fuelLiters, fuelCoverage }: EngineUsage): string {
  if (engineHours === 0) return 'Sin actividad'
  if (fuelLiters === null) return 'Sin medición de consumo'
  return fuelCoverage === 'PARCIAL' ? `${formatLiters(fuelLiters)}, medición parcial` : formatLiters(fuelLiters)
}

export function describeArea({ estimatedHectares, missingWorkingWidth }: MachineUsage): string {
  if (estimatedHectares === null) return missingWorkingWidth ? 'Falta el ancho de labor' : 'Sin labores en órdenes'
  const area = `${formatAmount(estimatedHectares)} ha`
  return missingWorkingWidth ? `${area}, falta el ancho de labor en otra orden` : area
}

export function describeFuelPerHectare(machine: MachineUsage): string {
  const { usage, estimatedHectares, estimatedLitersPerHectare } = machine
  if (estimatedLitersPerHectare !== null) return `${formatNumber(estimatedLitersPerHectare)} L/ha`
  if (estimatedHectares === null) return describeArea(machine)
  if (estimatedHectares === 0) return 'Sin superficie trabajada'
  return usage.fuelLiters === null ? 'Sin medición de consumo' : 'Medición de consumo incompleta'
}
