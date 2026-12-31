import { useQuery } from '@tanstack/react-query'
import { activeAlertsQuery } from '@/api/queries'
import { ButtonLink } from '@/components/ButtonLink'
import { Page } from '@/components/Page'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { ActiveAlerts } from './ActiveAlerts'
import { ResolvedAlerts } from './ResolvedAlerts'

export default function AlertsPage() {
  const alerts = useQuery(activeAlertsQuery)

  return (
    <Page>
      <div className="flex flex-wrap items-center justify-between gap-x-8 gap-y-3">
        <h1 className="text-3xl leading-tight font-bold">{describeCount(alerts.data?.length)}</h1>
        <ButtonLink to="/alertas/reglas" variant="outline">
          Reglas de alerta
        </ButtonLink>
      </div>
      {alerts.isError && <Warning>No se pudieron actualizar las alertas: {alerts.error.message}.</Warning>}
      {alerts.isPending && <Skeleton className="h-[460px]" />}
      {alerts.data && alerts.data.length > 0 && (
        <ActiveAlerts alerts={alerts.data} updatedAt={alerts.dataUpdatedAt} />
      )}
      <ResolvedAlerts />
    </Page>
  )
}

function describeCount(count: number | undefined): string {
  if (count === undefined) return 'Alertas'
  if (count === 0) return 'No hay alertas activas'
  return count === 1 ? '1 alerta activa' : `${count} alertas activas`
}
