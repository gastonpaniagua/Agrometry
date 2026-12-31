import { useInfiniteQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { resolvedAlertsQuery } from '@/api/queries'
import type { Alert } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { formatDayTime, formatDuration } from '@/lib/format'
import { ALERT_INFO, formatAlertValue } from './alertInfo'

const COLUMNS = ['Alerta', 'Máquina', 'Peor valor', 'Empezó', 'Duró', 'Cómo se cerró']

export function ResolvedAlerts() {
  const history = useInfiniteQuery(resolvedAlertsQuery)
  const alerts = history.data?.pages.flatMap(({ content }) => content)

  return (
    <section aria-labelledby="resolved-title" className="flex flex-col gap-4 rounded-lg bg-card p-5">
      <h2 id="resolved-title" className="text-xl leading-tight font-bold">
        Resueltas
      </h2>
      {history.isError && <Warning>No se pudo cargar el historial: {history.error.message}.</Warning>}
      {history.isPending && <Skeleton className="h-40" />}
      {alerts?.length === 0 && <p className="text-muted-foreground">Todavía no hay alertas resueltas.</p>}
      {alerts && alerts.length > 0 && (
        <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Tabla de alertas resueltas">
          <table className="w-full min-w-[860px] text-left">
            <thead>
              <tr className="border-b-2 border-foreground text-sm text-muted-foreground">
                {COLUMNS.map((column) => (
                  <th key={column} scope="col" className="px-3 pb-2 font-semibold">
                    {column}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {alerts.map((alert) => (
                <ResolvedRow key={alert.id} alert={alert} />
              ))}
            </tbody>
          </table>
        </div>
      )}
      {history.hasNextPage && (
        <Button
          variant="outline"
          className="self-center"
          disabled={history.isFetchingNextPage}
          onClick={() => history.fetchNextPage()}
        >
          {history.isFetchingNextPage ? 'Cargando…' : 'Ver más'}
        </Button>
      )}
    </section>
  )
}

function ResolvedRow({ alert }: { alert: Alert }) {
  const { type, threshold, extremeValue, startedAt, resolvedAt } = alert
  return (
    <tr className="border-b align-top last:border-b-0 *:px-3 *:py-[11px]">
      <th scope="row" className="font-semibold">
        {ALERT_INFO[type].label}
      </th>
      <td>
        <Link to={`/maquinas/${alert.machineId}`} className="underline-offset-4 hover:underline">
          {alert.machineCode}
        </Link>
      </td>
      <td>
        {extremeValue !== null && threshold !== null
          ? `${formatAlertValue(type, extremeValue)} (límite ${formatAlertValue(type, threshold)})`
          : 'No aplica'}
      </td>
      <td>{formatDayTime(startedAt)}</td>
      <td>{resolvedAt && formatDuration(startedAt, resolvedAt)}</td>
      <td>{alert.resolvedByName ?? 'Sola'}</td>
    </tr>
  )
}
