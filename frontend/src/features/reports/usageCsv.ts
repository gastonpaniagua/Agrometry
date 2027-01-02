import type { MachineUsage, UsageReport } from '@/api/types'
import { MACHINE_TYPE_LABELS } from '@/features/fleet/status'
import { toCsv, type CsvValue } from '@/lib/csv'
import { describeArea, describeFuelPerHectare } from './usageInfo'

const COLUMNS: { title: string; value: (machine: MachineUsage, report: UsageReport) => CsvValue }[] = [
  { title: 'Desde', value: (_, { from }) => from },
  { title: 'Hasta', value: (_, { to }) => to },
  { title: 'Máquina', value: ({ machineCode }) => machineCode },
  { title: 'Tipo', value: ({ machineType }) => MACHINE_TYPE_LABELS[machineType] },
  { title: 'Motor encendido (h)', value: ({ usage }) => usage.engineHours },
  { title: 'Trabajando (h)', value: ({ usage }) => usage.workingHours },
  { title: 'En transporte (h)', value: ({ usage }) => usage.transportHours },
  { title: 'En ralentí (h)', value: ({ usage }) => usage.idleHours },
  { title: 'Combustible (L)', value: ({ usage }) => usage.fuelLiters },
  { title: 'Superficie estimada (ha)', value: ({ estimatedHectares }) => estimatedHectares },
  { title: 'Consumo estimado (L/ha)', value: ({ estimatedLitersPerHectare }) => estimatedLitersPerHectare },
  { title: 'Observaciones', value: describeGaps },
]

/** Sin fila de total: al sumar una columna en la planilla se contaría dos veces. */
export const usageCsv = (report: UsageReport) =>
  toCsv([
    COLUMNS.map(({ title }) => title),
    ...report.machines.map((machine) => COLUMNS.map(({ value }) => value(machine, report))),
  ])

export const usageCsvName = ({ from, to }: UsageReport) => `uso-flota_${from}_${to}.csv`

/** Por qué hay celdas vacías o valores parciales. Un mismo motivo puede explicar varias columnas. */
function describeGaps(machine: MachineUsage): string {
  const { usage, estimatedHectares, missingWorkingWidth, estimatedLitersPerHectare } = machine
  if (usage.engineHours === 0) return 'Sin actividad'

  const reasons = new Set<string>()
  if (usage.fuelCoverage === 'SIN_DATOS') reasons.add('Sin medición de consumo')
  if (usage.fuelCoverage === 'PARCIAL') reasons.add('Medición de consumo incompleta')
  if (estimatedHectares === null) reasons.add(describeArea(machine))
  else if (missingWorkingWidth) reasons.add('Falta el ancho de labor en otra orden')
  if (estimatedLitersPerHectare === null) reasons.add(describeFuelPerHectare(machine))
  return [...reasons].join('. ')
}
