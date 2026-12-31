import type { Alert, Field, MachineStatus } from '@/api/types'
import { focusPoints } from '@/features/fleet/mapFocus'
import { MachineMarker } from '@/features/fleet/MachineMarker'
import { BaseMap, FitBounds } from '@/features/map/BaseMap'
import { fieldAt } from '@/features/map/geometry'

interface Props {
  alert: Alert
  /** Sin definir mientras carga la flota. */
  machine: MachineStatus | undefined
  machineAlerts: Alert[]
  fields: Field[]
  scrollIntoView: boolean
}

export function AlertMap({ alert, machine, machineAlerts, fields, scrollIntoView }: Props) {
  const field = machine && fieldAt(machine.location, fields)
  const machines = machine ? [machine] : []

  return (
    <section
      aria-label="Ubicación de la alerta elegida"
      className="relative isolate min-h-[460px] min-w-0 overflow-hidden rounded-lg bg-land lg:flex-[2_1_460px]"
    >
      <BaseMap fields={fields}>
        {machine && <MachineMarker key={machine.machineId} machine={machine} alerts={machineAlerts} selected />}
        <FitBounds
          points={focusPoints({ kind: 'machine', id: alert.machineId }, fields, machines)}
          trigger={alert.id}
          ready={machine !== undefined}
          scrollIntoView={scrollIntoView}
        />
      </BaseMap>
      {machine && (
        <p className="absolute top-4 left-4 rounded-md bg-highlight px-3.5 py-2">
          <strong className="block text-[17px] leading-tight">
            {field?.establishmentName ?? (machine.location ? 'Fuera de los lotes' : 'Sin ubicación')}
          </strong>
          <span className="text-sm">
            {field ? [field.name, field.currentCrop?.toLowerCase()].filter(Boolean).join(', ') : machine.machineCode}
          </span>
        </p>
      )}
    </section>
  )
}
