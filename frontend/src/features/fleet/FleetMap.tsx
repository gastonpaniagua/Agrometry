import type { Alert, Field, MachineStatus } from '@/api/types'
import { BaseMap, FitBounds } from '@/features/map/BaseMap'
import { StatusLegend } from '@/features/map/StatusLegend'
import { MachineMarker } from './MachineMarker'
import { focusPoints, type MapFocus } from './mapFocus'

interface Props {
  fields: Field[]
  machines: MachineStatus[]
  alerts: Alert[]
  updatedAt: number
  focus: MapFocus
  /** Evita encuadrar el mapa antes de tener los lotes. */
  ready: boolean
}

export function FleetMap({ fields, machines, alerts, updatedAt, focus, ready }: Props) {
  return (
    <div className="flex h-full min-h-0 flex-col overflow-hidden rounded-xl bg-card ring-1 ring-foreground/10">
      <BaseMap fields={fields}>
        {machines.map((machine) => (
          <MachineMarker key={machine.machineId} machine={machine} alerts={alerts} updatedAt={updatedAt} />
        ))}
        <FitBounds
          points={focusPoints(focus, fields, machines)}
          trigger={focus}
          ready={ready}
          scrollIntoView={focus.kind === 'machine'}
        />
      </BaseMap>
      <StatusLegend>
        <li className="flex items-center gap-1.5">
          <span className="size-4 rounded-full border-2 border-dashed border-foreground" aria-hidden="true" />
          Sin comunicación
        </li>
      </StatusLegend>
    </div>
  )
}
