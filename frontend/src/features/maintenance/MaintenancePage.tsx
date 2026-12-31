import { useQuery } from '@tanstack/react-query'
import { useSearchParams } from 'react-router'
import { currentUserQuery, fleetOverviewQuery, maintenancePlansQuery } from '@/api/queries'
import { canServiceMachines } from '@/auth/permissions'
import { Page } from '@/components/Page'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { summarize } from './maintenanceInfo'
import { MaintenancePlans } from './MaintenancePlans'
import { ServiceForm } from './ServiceForm'
import { ServiceHistory } from './ServiceHistory'

export default function MaintenancePage() {
  const [searchParams] = useSearchParams()
  const plans = useQuery(maintenancePlansQuery)
  const { data: overview } = useQuery(fleetOverviewQuery)
  const { data: user } = useQuery(currentUserQuery)
  const canEdit = canServiceMachines(user)
  const machines = overview?.machines ?? []

  return (
    <Page>
      <div className="flex flex-col gap-1">
        <h1 className="text-3xl leading-tight font-bold">{plans.data ? summarize(plans.data) : 'Mantenimiento'}</h1>
        <p className="text-muted-foreground">Las horas salen del horómetro de cada máquina.</p>
      </div>
      {plans.isError && <Warning>No se pudieron actualizar los planes: {plans.error.message}.</Warning>}
      <div className="flex flex-col gap-5 lg:flex-row lg:items-start">
        <div className="flex min-w-0 flex-col gap-5 lg:flex-[999_1_560px]">
          {plans.isPending && <Skeleton className="h-72" />}
          {plans.data && <MaintenancePlans plans={plans.data} machines={machines} canEdit={canEdit} />}
          <ServiceHistory />
        </div>
        {canEdit && plans.data && machines.length > 0 && (
          <ServiceForm plans={plans.data} machines={machines} initialPlanId={searchParams.get('plan')} />
        )}
      </div>
    </Page>
  )
}
