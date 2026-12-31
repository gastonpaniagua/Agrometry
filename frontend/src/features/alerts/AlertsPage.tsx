import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router'
import { activeAlertsQuery, resolvedAlertsQuery } from '@/api/queries'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { AlertList } from './AlertList'

export default function AlertsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const showsResolved = searchParams.get('ver') === 'resueltas'

  return (
    <main className="grid content-start gap-3 p-3 lg:overflow-y-auto">
      <div className="flex flex-wrap items-center gap-2">
        <h1 className="mr-2 text-xl font-semibold">Alertas</h1>
        <div role="group" aria-label="Estado de las alertas" className="flex gap-2">
          <Button
            size="sm"
            variant={showsResolved ? 'outline' : 'default'}
            aria-pressed={!showsResolved}
            onClick={() => setSearchParams({}, { replace: true })}
          >
            Activas
          </Button>
          <Button
            size="sm"
            variant={showsResolved ? 'default' : 'outline'}
            aria-pressed={showsResolved}
            onClick={() => setSearchParams({ ver: 'resueltas' }, { replace: true })}
          >
            Resueltas
          </Button>
        </div>
        <Link to="/alertas/reglas" className="ml-auto text-sm underline-offset-4 hover:underline">
          Reglas de alerta
        </Link>
      </div>
      {showsResolved ? <ResolvedAlerts /> : <ActiveAlerts />}
    </main>
  )
}

function ActiveAlerts() {
  const alerts = useQuery(activeAlertsQuery)
  return (
    <>
      {alerts.isError && <Warning>No se pudieron actualizar las alertas: {alerts.error.message}.</Warning>}
      {alerts.isPending && <Skeleton className="h-40" />}
      {alerts.data?.length === 0 && <Empty>No hay alertas activas.</Empty>}
      {alerts.data && alerts.data.length > 0 && (
        <AlertList label="Alertas activas" alerts={alerts.data} updatedAt={alerts.dataUpdatedAt} />
      )}
    </>
  )
}

function ResolvedAlerts() {
  const history = useInfiniteQuery(resolvedAlertsQuery)
  const alerts = history.data?.pages.flatMap(({ content }) => content)
  return (
    <>
      {history.isError && <Warning>No se pudo cargar el historial: {history.error.message}.</Warning>}
      {history.isPending && <Skeleton className="h-40" />}
      {alerts?.length === 0 && <Empty>Todavía no hay alertas resueltas.</Empty>}
      {alerts && alerts.length > 0 && (
        <AlertList label="Alertas resueltas" alerts={alerts} updatedAt={history.dataUpdatedAt} />
      )}
      {history.hasNextPage && (
        <Button
          variant="outline"
          className="justify-self-center"
          disabled={history.isFetchingNextPage}
          onClick={() => history.fetchNextPage()}
        >
          {history.isFetchingNextPage ? 'Cargando…' : 'Ver más'}
        </Button>
      )}
    </>
  )
}

function Empty({ children }: { children: string }) {
  return (
    <p role="status" className="rounded-xl bg-card p-3 text-sm ring-1 ring-foreground/10">
      {children}
    </p>
  )
}
