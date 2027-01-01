import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { activeAlertsQuery, currentUserQuery, establishmentsQuery, fieldsQuery, fleetOverviewQuery } from '@/api/queries'
import type { Alert, Field, FleetOverview, MachineStatus } from '@/api/types'
import { canManageFleet } from '@/auth/permissions'
import { Page } from '@/components/Page'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { BaseMap, FitBounds } from '@/features/map/BaseMap'
import { fieldAt } from '@/features/map/geometry'
import { formatTime } from '@/lib/format'
import { EstablishmentTabs } from './EstablishmentTabs'
import { FleetFilters } from './FleetFilters'
import { FleetSummary } from './FleetSummary'
import { filterMachines, NO_FILTERS } from './filters'
import { MachineList } from './MachineList'
import { MachineMarker } from './MachineMarker'
import { MachinePanel } from './MachinePanel'
import { focusPoints, type MapFocus } from './mapFocus'

export default function FleetPage() {
  const overview = useQuery(fleetOverviewQuery)
  const fields = useQuery(fieldsQuery)
  const alerts = useQuery(activeAlertsQuery)

  if (!overview.data && overview.isError) {
    return (
      <Page>
        <Warning>No se pudo cargar la flota: {overview.error.message}.</Warning>
      </Page>
    )
  }

  // Los lotes y las alertas deciden qué máquina se muestra al entrar.
  if (!overview.data || fields.isPending || alerts.isPending) {
    return (
      <Page>
        <p className="sr-only" role="status">
          Cargando la flota…
        </p>
        <Skeleton className="h-[560px]" />
        <Skeleton className="h-24" />
      </Page>
    )
  }

  return (
    <main className="flex flex-1 flex-col">
      <h1 className="sr-only">Flota</h1>
      <div className="grid gap-2 px-4 not-empty:py-3">
        {overview.isError && (
          <Warning>
            No se pudo actualizar la flota. Los datos son de las {formatTime(overview.dataUpdatedAt)}.
          </Warning>
        )}
        {fields.isError && <Warning>No se pudieron cargar los lotes.</Warning>}
        {alerts.isError && <Warning>No se pudieron actualizar las alertas.</Warning>}
      </div>
      <LiveFleet
        overview={overview.data}
        fields={fields.data ?? []}
        alerts={alerts.data ?? []}
        updatedAt={overview.dataUpdatedAt}
      />
    </main>
  )
}

interface LiveFleetProps {
  overview: FleetOverview
  fields: Field[]
  alerts: Alert[]
  updatedAt: number
}

function LiveFleet({ overview, fields, alerts, updatedAt }: LiveFleetProps) {
  const establishments = useQuery(establishmentsQuery)
  const { data: user } = useQuery(currentUserQuery)
  const [filters, setFilters] = useState(NO_FILTERS)
  // Se elige una sola vez: una alerta nueva no debe cambiar la máquina que está mirando el usuario.
  const [selectedId, setSelectedId] = useState(() => mostUrgent(overview.machines, alerts)?.machineId ?? null)
  const [focus, setFocus] = useState<MapFocus>(() => {
    const selected = overview.machines.find(({ machineId }) => machineId === selectedId)
    const id = establishmentOf(selected, fields)
    return id ? { kind: 'establishment', id } : { kind: 'fleet' }
  })

  const machines = filterMachines(overview.machines, filters)
  const selected = overview.machines.find(({ machineId }) => machineId === selectedId)

  function selectMachine(id: string) {
    setSelectedId(id)
    if (overview.machines.find(({ machineId }) => machineId === id)?.location) {
      setFocus({ kind: 'machine', id })
    }
  }

  function showEstablishment(id: string | null) {
    setFocus(id ? { kind: 'establishment', id } : { kind: 'fleet' })
    if (id && establishmentOf(selected, fields) !== id) {
      const inside = machines.filter((machine) => establishmentOf(machine, fields) === id)
      setSelectedId((current) => mostUrgent(inside, alerts)?.machineId ?? current)
    }
  }

  return (
    <>
      <div className="relative isolate min-h-[680px] flex-1 overflow-hidden bg-land max-sm:[&_.leaflet-control-zoom]:hidden sm:min-h-[560px]">
        <BaseMap fields={fields} zoomPosition="bottomleft">
          {machines.map((machine) => (
            <MachineMarker
              key={machine.machineId}
              machine={machine}
              alerts={alerts}
              selected={machine.machineId === selectedId}
              onSelect={setSelectedId}
            />
          ))}
          <FitBounds
            points={focusPoints(focus, fields, machines)}
            trigger={focus}
            ready
            scrollIntoView={focus.kind === 'machine'}
            withPanel
          />
        </BaseMap>
        <EstablishmentTabs
          establishments={establishments.data ?? []}
          machineCounts={countByEstablishment(overview.machines, fields)}
          totalMachines={overview.totalMachines}
          activeId={activeEstablishment(focus, overview.machines, fields)}
          onChange={showEstablishment}
          canEditFields={canManageFleet(user)}
        />
        {selected && (
          <MachinePanel
            machine={selected}
            alerts={alerts.filter(({ machineId }) => machineId === selected.machineId)}
            fields={fields}
            updatedAt={updatedAt}
          />
        )}
      </div>
      <section aria-label="Todas las máquinas" className="flex flex-col gap-2.5 px-4 pt-3.5 pb-4">
        {establishments.isError && <Warning>No se pudieron cargar los establecimientos.</Warning>}
        <div className="flex flex-wrap items-center justify-between gap-x-8 gap-y-2">
          <FleetSummary overview={overview} />
          <FleetFilters filters={filters} onChange={setFilters} />
        </div>
        <MachineList
          machines={machines}
          alerts={alerts}
          fields={fields}
          updatedAt={updatedAt}
          selectedId={selectedId}
          onSelect={selectMachine}
        />
      </section>
    </>
  )
}

const establishmentOf = (machine: MachineStatus | undefined, fields: Field[]) =>
  machine && fieldAt(machine.location, fields)?.establishmentId

/** La primera con una alerta crítica; si no hay, con cualquier alerta; si no, la primera de la lista. */
function mostUrgent(machines: MachineStatus[], alerts: Alert[]): MachineStatus | undefined {
  const hasAlert = (candidates: Alert[]) =>
    machines.find(({ machineId }) => candidates.some((alert) => alert.machineId === machineId))
  return hasAlert(alerts.filter(({ severity }) => severity === 'CRITICA')) ?? hasAlert(alerts) ?? machines[0]
}

function countByEstablishment(machines: MachineStatus[], fields: Field[]): Map<string, number> {
  const counts = new Map<string, number>()
  for (const machine of machines) {
    const id = establishmentOf(machine, fields)
    if (id) counts.set(id, (counts.get(id) ?? 0) + 1)
  }
  return counts
}

function activeEstablishment(focus: MapFocus, machines: MachineStatus[], fields: Field[]) {
  if (focus.kind === 'fleet') return null
  if (focus.kind === 'establishment') return focus.id
  return establishmentOf(
    machines.find(({ machineId }) => machineId === focus.id),
    fields,
  )
}
