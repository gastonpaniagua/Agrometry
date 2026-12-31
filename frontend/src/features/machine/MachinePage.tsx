import { useQuery } from '@tanstack/react-query'
import { ArrowLeft } from 'lucide-react'
import { Link, useParams, useSearchParams } from 'react-router'
import { ApiError } from '@/api/client'
import { activeAlertsQuery, fieldsQuery, machineActivityQuery, machineQuery, machineStatusQuery } from '@/api/queries'
import type { Machine, MachineStatus } from '@/api/types'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { AlertList } from '@/features/alerts/AlertList'
import { MachineBadges } from '@/features/fleet/MachineBadges'
import { MachineActivity } from '@/features/fleet/MachineList'
import { MACHINE_TYPE_LABELS } from '@/features/fleet/status'
import { formatNumber, formatTime } from '@/lib/format'
import { isLive, parseRange } from '@/lib/timeRange'
import { RangePicker } from './RangePicker'
import { TelemetryCharts } from './TelemetryCharts'
import { TrackMap } from './TrackMap'

export default function MachinePage() {
  const { machineId = '' } = useParams()
  // La clave evita mostrar por un instante el recorrido de la máquina anterior.
  return <MachineDetail key={machineId} machineId={machineId} />
}

function MachineDetail({ machineId }: { machineId: string }) {
  const [searchParams, setSearchParams] = useSearchParams()
  const range = parseRange(searchParams.get('periodo'))
  const machine = useQuery(machineQuery(machineId))
  const status = useQuery(machineStatusQuery(machineId))
  const activity = useQuery(machineActivityQuery(machineId, range))
  const fields = useQuery(fieldsQuery)
  const alerts = useQuery(activeAlertsQuery)

  if (machine.isError) {
    // Un identificador mal escrito en la URL devuelve 400 y para el usuario es lo mismo.
    const notFound = machine.error instanceof ApiError && [400, 404].includes(machine.error.status)
    return (
      <main className="grid gap-3 p-3">
        <BackLink />
        <Warning>
          {notFound ? 'No encontramos esa máquina.' : `No se pudo cargar la máquina: ${machine.error.message}.`}
        </Warning>
      </main>
    )
  }

  const machineAlerts = alerts.data?.filter((alert) => alert.machineId === machineId) ?? []
  const showsPresent = !status.data || isLive(range, status.dataUpdatedAt)

  return (
    <main className="grid content-start gap-3 p-3 lg:overflow-y-auto">
      <BackLink />
      {machine.data && <MachineHeader machine={machine.data} status={status.data} updatedAt={status.dataUpdatedAt} />}
      {alerts.isError && <Warning>No se pudieron actualizar las alertas.</Warning>}
      {machineAlerts.length > 0 && (
        <AlertList label="Alertas activas de la máquina" alerts={machineAlerts} updatedAt={alerts.dataUpdatedAt} />
      )}
      <RangePicker
        range={range}
        onChange={(periodo) => setSearchParams({ periodo }, { replace: true })}
      />
      {(status.isError || activity.isError) && (
        <Warning>
          No se pudieron actualizar los datos.
          {activity.data && ` Los que ves son de las ${formatTime(activity.dataUpdatedAt)}.`}
        </Warning>
      )}
      {activity.data ? (
        <div className={`grid gap-3 transition-opacity ${activity.isPlaceholderData ? 'opacity-50' : ''}`}>
          {activity.data.track.length === 0 && activity.data.series.points.length === 0 && (
            <p role="status" className="rounded-xl bg-card p-3 text-sm ring-1 ring-foreground/10">
              La máquina no registró datos en este período.
            </p>
          )}
          <TrackMap
            fields={fields.data ?? []}
            track={activity.data.track}
            machine={showsPresent ? (status.data ?? null) : null}
            alerts={machineAlerts}
            updatedAt={status.dataUpdatedAt}
            range={range}
            ready={!activity.isPlaceholderData}
          />
          <TelemetryCharts series={activity.data.series} from={activity.data.from} to={activity.data.to} />
        </div>
      ) : (
        !activity.isError && <Skeleton className="h-[28rem]" />
      )}
    </main>
  )
}

function BackLink() {
  return (
    <Link to="/" className="flex w-fit items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground">
      <ArrowLeft className="size-4" aria-hidden="true" />
      Volver a la flota
    </Link>
  )
}

interface HeaderProps {
  machine: Machine
  status: MachineStatus | undefined
  updatedAt: number
}

function MachineHeader({ machine, status, updatedAt }: HeaderProps) {
  const description = [
    MACHINE_TYPE_LABELS[machine.type],
    `${machine.brand} ${machine.model}`,
    machine.manufactureYear,
    machine.workingWidthM && `${formatNumber(machine.workingWidthM)} m de labor`,
  ]
  return (
    <section
      aria-label="Datos de la máquina"
      className="flex flex-wrap items-start justify-between gap-3 rounded-xl bg-card p-3 ring-1 ring-foreground/10"
    >
      <div className="grid gap-0.5">
        <h1 className="text-xl font-semibold">{machine.code}</h1>
        <p className="text-sm text-muted-foreground">{description.filter(Boolean).join(' · ')}</p>
        <p className="text-sm">Operador: {machine.currentOperator?.operatorName ?? 'sin asignar'}</p>
      </div>
      {status && (
        <div className="grid gap-1.5">
          <MachineBadges machine={status} />
          <MachineActivity machine={status} updatedAt={updatedAt} />
        </div>
      )}
    </section>
  )
}
