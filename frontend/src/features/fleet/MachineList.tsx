import type { Alert, Field, MachineStatus } from '@/api/types'
import { ALERT_INFO, bySeverity, sensorAlerts } from '@/features/alerts/alertInfo'
import { describePlace } from '@/features/map/geometry'
import { formatElapsed, formatNumber } from '@/lib/format'
import { StatusDot } from './StatusDot'
import { CONNECTION_LABELS, connectionOf, statusInfo } from './status'

interface Props {
  machines: MachineStatus[]
  alerts: Alert[]
  fields: Field[]
  updatedAt: number
  selectedId: string | null
  onSelect: (machineId: string) => void
}

export function MachineList({ machines, alerts, fields, updatedAt, selectedId, onSelect }: Props) {
  if (machines.length === 0) {
    return <p className="text-muted-foreground">Ninguna máquina coincide con los filtros.</p>
  }

  return (
    <ul
      aria-label="Máquinas"
      className="grid grid-cols-[repeat(auto-fit,minmax(min(205px,100%),1fr))] gap-2.5"
    >
      {machines.map((machine) => (
        <li key={machine.machineId} className="min-w-0">
          <button
            type="button"
            className="flex h-full w-full cursor-pointer flex-col gap-1 rounded-md bg-card px-3 py-2.5 text-left ring-1 ring-border hover:ring-input aria-pressed:ring-3 aria-pressed:ring-primary"
            aria-pressed={machine.machineId === selectedId}
            onClick={() => onSelect(machine.machineId)}
          >
            <strong className="text-[17px] break-words">{machine.machineCode}</strong>
            <span className="flex items-center gap-2 text-[15px]">
              <StatusDot machine={machine} />
              <span>{describeStatus(machine)}</span>
            </span>
            <MachineNotes
              machine={machine}
              alerts={alerts.filter(({ machineId }) => machineId === machine.machineId)}
              fields={fields}
              updatedAt={updatedAt}
            />
          </button>
        </li>
      ))}
    </ul>
  )
}

/** Sin señal se sigue mostrando el último estado: son dimensiones independientes. */
function describeStatus(machine: MachineStatus): string {
  const connection = connectionOf(machine)
  if (connection === 'NUNCA') return CONNECTION_LABELS.NUNCA
  const { label } = statusInfo(machine.operationalStatus)
  if (connection === 'SIN_COMUNICACION') {
    return machine.operationalStatus ? `Último estado: ${label.toLowerCase()}` : label
  }
  const speed = machine.lastMeasurement?.speedKmh
  const moving = machine.operationalStatus === 'TRABAJANDO' || machine.operationalStatus === 'EN_TRANSPORTE'
  return moving && speed != null ? `${label}, ${formatNumber(speed)} km/h` : label
}

interface MachineNotesProps {
  machine: MachineStatus
  alerts: Alert[]
  fields: Field[]
  updatedAt: number
}

/** Si algo requiere atención, ocupa el lugar de la ubicación. */
function MachineNotes({ machine, alerts, fields, updatedAt }: MachineNotesProps) {
  const offline = machine.connectivity === 'SIN_COMUNICACION'
  const measured = sensorAlerts(alerts).toSorted(bySeverity)
  if (!offline && measured.length === 0) {
    return <span className="text-[15px] text-muted-foreground">{describePlace(machine.location, fields)}</span>
  }
  return (
    <span className="grid text-[15px] font-semibold">
      {offline && (
        <span className="text-destructive">
          Sin comunicación
          {machine.lastCommunicationAt && `, ${formatElapsed(machine.lastCommunicationAt, updatedAt)}`}
        </span>
      )}
      {measured.map(({ id, type, severity }) => (
        <span key={id} className={severity === 'CRITICA' ? 'text-destructive' : 'text-warning'}>
          {ALERT_INFO[type].label}
        </span>
      ))}
    </span>
  )
}
