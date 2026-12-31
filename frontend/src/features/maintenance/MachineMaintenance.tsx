import { useQuery } from '@tanstack/react-query'
import { maintenancePlansQuery } from '@/api/queries'
import type { MaintenanceStatus } from '@/api/types'
import { ButtonLink } from '@/components/ButtonLink'
import { describeDue } from './maintenanceInfo'

const TITLES: Record<MaintenanceStatus, string> = {
  VENCIDO: 'Servicio vencido',
  PROXIMO: 'Servicio próximo',
  AL_DIA: 'Próximo servicio',
}

/** El servicio más urgente de una máquina. */
export function MachineMaintenance({ machineId }: { machineId: string }) {
  const { data: plans, isError } = useQuery(maintenancePlansQuery)
  const plan = plans?.find((candidate) => candidate.machineId === machineId)
  if (!plans && !isError) return null

  return (
    <section aria-labelledby="machine-service-title" className="flex flex-col gap-2 rounded-lg bg-card p-5">
      <h2 id="machine-service-title" className="text-xl leading-tight font-bold">
        {plan ? TITLES[plan.status] : 'Mantenimiento'}
      </h2>
      <p>{describe()}</p>
      <ButtonLink to="/mantenimiento" variant="outline">
        Ver mantenimiento
      </ButtonLink>
    </section>
  )

  function describe() {
    if (plan) return `${plan.name}: ${describeDue(plan)}.`
    return plans ? 'Esta máquina no tiene planes.' : 'No se pudieron cargar los planes.'
  }
}
