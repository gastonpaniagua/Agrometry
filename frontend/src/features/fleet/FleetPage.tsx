import { useQuery } from '@tanstack/react-query'
import { TriangleAlert } from 'lucide-react'
import { useState } from 'react'
import { establishmentsQuery, fieldsQuery, fleetOverviewQuery } from '@/api/queries'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Skeleton } from '@/components/ui/skeleton'
import { formatTime } from '@/lib/format'
import { FleetFilters } from './FleetFilters'
import { FleetMap } from './FleetMap'
import { FleetSummary } from './FleetSummary'
import { filterMachines, NO_FILTERS } from './filters'
import { MachineList } from './MachineList'
import type { MapFocus } from './mapFocus'

export default function FleetPage() {
  const overview = useQuery(fleetOverviewQuery)
  const fields = useQuery(fieldsQuery)
  const establishments = useQuery(establishmentsQuery)
  const [filters, setFilters] = useState(NO_FILTERS)
  const [focus, setFocus] = useState<MapFocus>({ kind: 'fleet' })

  if (!overview.data) {
    return (
      <main className="grid gap-3 p-3">
        {overview.isError ? (
          <Warning>No se pudo cargar la flota: {overview.error.message}.</Warning>
        ) : (
          <>
            <p className="sr-only" role="status">
              Cargando la flota…
            </p>
            <Skeleton className="h-24" />
            <Skeleton className="h-96" />
          </>
        )}
      </main>
    )
  }

  const machines = filterMachines(overview.data.machines, filters)
  const selectedMachine =
    focus.kind === 'machine' ? overview.data.machines.find(({ machineId }) => machineId === focus.id) : undefined

  return (
    <main className="flex min-h-0 flex-1 flex-col gap-3 p-3">
      {overview.isError && (
        <Warning>
          No se pudo actualizar la flota. Los datos son de las {formatTime(overview.dataUpdatedAt)}.
        </Warning>
      )}
      {(fields.isError || establishments.isError) && (
        <Warning>No se pudieron cargar los lotes o los establecimientos.</Warning>
      )}
      <FleetSummary overview={overview.data} />
      <div className="grid min-h-0 flex-1 gap-3 lg:grid-cols-[20rem_1fr]">
        <section
          aria-label="Listado de máquinas"
          className="flex min-h-0 flex-col rounded-xl bg-card ring-1 ring-foreground/10"
        >
          <div className="grid gap-2 border-b p-3">
            <div className="grid gap-1.5">
              <Label htmlFor="map-focus">Ver en el mapa</Label>
              <NativeSelect
                id="map-focus"
                className="w-full"
                value={focus.kind === 'fleet' ? '' : focus.id}
                onChange={({ target }) =>
                  setFocus(target.value ? { kind: 'establishment', id: target.value } : { kind: 'fleet' })
                }
              >
                <NativeSelectOption value="">Toda la flota</NativeSelectOption>
                {selectedMachine && (
                  <NativeSelectOption value={selectedMachine.machineId}>
                    {selectedMachine.machineCode}
                  </NativeSelectOption>
                )}
                {establishments.data?.map(({ id, name, clientName }) => (
                  <NativeSelectOption key={id} value={id}>
                    {name} ({clientName})
                  </NativeSelectOption>
                ))}
              </NativeSelect>
            </div>
            <FleetFilters filters={filters} onChange={setFilters} />
          </div>
          <div className="min-h-0 overflow-y-auto">
            <MachineList
              machines={machines}
              updatedAt={overview.dataUpdatedAt}
              selectedId={selectedMachine?.machineId ?? null}
              onSelect={(id) => setFocus({ kind: 'machine', id })}
            />
          </div>
        </section>
        <FleetMap
          fields={fields.data ?? []}
          machines={machines}
          updatedAt={overview.dataUpdatedAt}
          focus={focus}
          ready={!fields.isPending}
        />
      </div>
    </main>
  )
}

function Warning({ children }: { children: React.ReactNode }) {
  return (
    <Alert variant="destructive">
      <TriangleAlert aria-hidden="true" />
      <AlertDescription>{children}</AlertDescription>
    </Alert>
  )
}
