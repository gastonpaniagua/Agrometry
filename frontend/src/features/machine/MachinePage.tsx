import { useQuery } from '@tanstack/react-query'
import { useParams, useSearchParams } from 'react-router'
import { ApiError } from '@/api/client'
import {
  activeAlertsQuery,
  alertRulesQuery,
  fieldsQuery,
  machineActivityQuery,
  machineQuery,
  machineStatusQuery,
} from '@/api/queries'
import type { Machine } from '@/api/types'
import { BackLink } from '@/components/BackLink'
import { Page } from '@/components/Page'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { MACHINE_TYPE_LABELS } from '@/features/fleet/status'
import { MachineMaintenance } from '@/features/maintenance/MachineMaintenance'
import { ServiceHistory } from '@/features/maintenance/ServiceHistory'
import { formatTime } from '@/lib/format'
import { isLive, parseRange } from '@/lib/timeRange'
import { CurrentStatus } from './CurrentStatus'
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
  const rules = useQuery(alertRulesQuery(machineId))

  if (machine.isError) {
    // Un identificador mal escrito en la URL devuelve 400 y para el usuario es lo mismo.
    const notFound = machine.error instanceof ApiError && [400, 404].includes(machine.error.status)
    return (
      <Page>
        <BackLink to="/">Volver al mapa</BackLink>
        <Warning>
          {notFound ? 'No encontramos esa máquina.' : `No se pudo cargar la máquina: ${machine.error.message}.`}
        </Warning>
      </Page>
    )
  }

  const machineAlerts = alerts.data?.filter((alert) => alert.machineId === machineId) ?? []
  const showsPresent = !status.data || isLive(range, status.dataUpdatedAt)
  const temperatureRule = rules.data?.find(({ type }) => type === 'TEMPERATURA_MOTOR')
  const fading = `transition-opacity ${activity.isPlaceholderData ? 'opacity-50' : ''}`

  return (
    <Page>
      <div className="flex flex-wrap items-end justify-between gap-x-8 gap-y-4">
        <div className="flex min-h-[92px] flex-col gap-1">
          <BackLink to="/">Volver al mapa</BackLink>
          {machine.data && (
            <>
              <h1 className="text-3xl leading-tight font-bold break-words">{machine.data.code}</h1>
              <p className="text-muted-foreground">{describeMachine(machine.data)}</p>
            </>
          )}
        </div>
        <RangePicker range={range} onChange={(periodo) => setSearchParams({ periodo }, { replace: true })} />
      </div>
      {alerts.isError && <Warning>No se pudieron actualizar las alertas.</Warning>}
      {(status.isError || activity.isError) && (
        <Warning>
          No se pudieron actualizar los datos.
          {activity.data && ` Los que ves son de las ${formatTime(activity.dataUpdatedAt)}.`}
        </Warning>
      )}
      {activity.data?.track.length === 0 && activity.data.series.points.length === 0 && (
        <p role="status" className="rounded-lg bg-card px-5 py-4">
          La máquina no registró datos en este período.
        </p>
      )}
      <div className="flex flex-col gap-5 lg:flex-row">
        {activity.data ? (
          <TrackMap
            className={`min-w-0 lg:flex-[999_1_520px] ${fading}`}
            fields={fields.data ?? []}
            track={activity.data.track}
            machine={showsPresent ? (status.data ?? null) : null}
            alerts={machineAlerts}
            range={range}
            ready={!activity.isPlaceholderData}
          />
        ) : (
          !activity.isError && <Skeleton className="h-[470px] lg:flex-[999_1_520px]" />
        )}
        <div className="flex min-w-0 flex-col gap-5 lg:flex-[1_1_330px]">
          {status.data && (
            <CurrentStatus
              machine={status.data}
              workingWidthM={machine.data?.workingWidthM ?? null}
              // El mantenimiento tiene su propio recuadro abajo.
              alerts={machineAlerts.filter(({ type }) => type !== 'MANTENIMIENTO')}
              fields={fields.data ?? []}
              updatedAt={status.dataUpdatedAt}
            />
          )}
          <MachineMaintenance machineId={machineId} />
        </div>
      </div>
      {activity.data && (
        <div className={fading}>
          <TelemetryCharts
            series={activity.data.series}
            from={activity.data.from}
            to={activity.data.to}
            temperatureLimit={temperatureRule?.enabled ? temperatureRule.threshold : null}
          />
        </div>
      )}
      <ServiceHistory machineId={machineId} />
    </Page>
  )
}

function describeMachine({ type, brand, model, manufactureYear, currentOperator }: Machine): string {
  const description = [MACHINE_TYPE_LABELS[type], `${brand} ${model}`, manufactureYear].filter(Boolean).join(', ')
  return `${description}. ${currentOperator ? `Opera ${currentOperator.operatorName}` : 'Sin operador asignado'}.`
}
