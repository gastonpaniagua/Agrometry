import { ChevronRight } from 'lucide-react'
import { Link } from 'react-router'
import type { MachineStatus } from '@/api/types'
import { formatDateTime, formatElapsed, formatNumber } from '@/lib/format'
import { MachineBadges } from './MachineBadges'
import { MACHINE_TYPE_LABELS } from './status'

interface Props {
  machines: MachineStatus[]
  updatedAt: number
  selectedId: string | null
  onSelect: (machineId: string) => void
}

export function MachineList({ machines, updatedAt, selectedId, onSelect }: Props) {
  if (machines.length === 0) {
    return <p className="p-3 text-sm text-muted-foreground">Ninguna máquina coincide con los filtros.</p>
  }

  return (
    <ul aria-label="Máquinas" className="divide-y">
      {machines.map((machine) => (
        <li key={machine.machineId} className="flex">
          <button
            type="button"
            className="grid min-w-0 flex-1 gap-1.5 p-3 text-left text-sm outline-none enabled:hover:bg-muted focus-visible:bg-muted aria-pressed:bg-accent"
            aria-pressed={machine.machineId === selectedId}
            disabled={!machine.location}
            onClick={() => onSelect(machine.machineId)}
          >
            <span className="flex items-baseline justify-between gap-2">
              <span className="font-medium">{machine.machineCode}</span>
              <span className="text-xs text-muted-foreground">{MACHINE_TYPE_LABELS[machine.machineType]}</span>
            </span>
            <MachineBadges machine={machine} />
            <MachineActivity machine={machine} updatedAt={updatedAt} />
          </button>
          <Link
            to={`/maquinas/${machine.machineId}`}
            aria-label={`Ver recorrido y gráficos de ${machine.machineCode}`}
            title="Ver recorrido y gráficos"
            className="grid w-9 place-items-center border-l text-muted-foreground outline-none hover:bg-muted focus-visible:bg-muted"
          >
            <ChevronRight className="size-4" aria-hidden="true" />
          </Link>
        </li>
      ))}
    </ul>
  )
}

export function MachineActivity({ machine, updatedAt }: { machine: MachineStatus; updatedAt: number }) {
  const speed = machine.connectivity === 'EN_LINEA' ? machine.lastMeasurement?.speedKmh : null
  return (
    <span className="flex flex-wrap justify-between gap-x-3 text-xs text-muted-foreground">
      {machine.lastCommunicationAt && (
        <span title={formatDateTime(machine.lastCommunicationAt)}>
          Último mensaje: {formatElapsed(machine.lastCommunicationAt, updatedAt)}
        </span>
      )}
      {speed != null && <span className="tabular-nums">{formatNumber(speed)} km/h</span>}
      {!machine.location && <span>Sin ubicación</span>}
    </span>
  )
}
