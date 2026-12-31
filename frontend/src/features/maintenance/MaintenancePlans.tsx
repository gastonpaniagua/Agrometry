import { useState } from 'react'
import { Link } from 'react-router'
import type { MachineStatus, MaintenancePlan } from '@/api/types'
import { Button } from '@/components/ui/button'
import { describeDue, describeInterval, MAINTENANCE_STATUS } from './maintenanceInfo'
import { PlanForm } from './PlanForm'

interface Props {
  plans: MaintenancePlan[]
  machines: MachineStatus[]
  canEdit: boolean
}

export function MaintenancePlans({ plans, machines, canEdit }: Props) {
  const [editing, setEditing] = useState<MaintenancePlan | 'new' | null>(null)

  return (
    <section aria-labelledby="plans-title" className="flex flex-col gap-4 rounded-lg bg-card p-5">
      <div className="flex flex-wrap items-center justify-between gap-2.5">
        <h2 id="plans-title" className="text-xl leading-tight font-bold">
          Planes preventivos
        </h2>
        {canEdit && machines.length > 0 && (
          <Button variant="outline" aria-expanded={editing === 'new'} onClick={() => setEditing('new')}>
            Nuevo plan
          </Button>
        )}
      </div>
      {editing && (
        <PlanForm
          key={editing === 'new' ? editing : editing.id}
          plan={editing === 'new' ? null : editing}
          machines={machines}
          onClose={() => setEditing(null)}
        />
      )}
      {plans.length === 0 ? (
        <p className="text-muted-foreground">Todavía no hay planes de mantenimiento.</p>
      ) : (
        <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Tabla de planes preventivos">
          <table className="w-full min-w-[740px] text-left">
            <thead>
              <tr className="border-b-2 border-foreground text-sm text-muted-foreground *:px-3 *:pb-2 *:font-semibold">
                <th scope="col" className="w-[23%]">
                  Máquina
                </th>
                <th scope="col" className="w-[31%]">
                  Plan
                </th>
                <th scope="col" className="w-[14%]">
                  Estado
                </th>
                <th scope="col">Desde el último servicio</th>
              </tr>
            </thead>
            <tbody>
              {plans.map((plan) => (
                <PlanRow key={plan.id} plan={plan} onEdit={canEdit ? () => setEditing(plan) : undefined} />
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

function PlanRow({ plan, onEdit }: { plan: MaintenancePlan; onEdit?: () => void }) {
  const { label, badge, bar } = MAINTENANCE_STATUS[plan.status]
  return (
    <tr className="border-b align-top last:border-b-0 *:px-3 *:py-[11px]">
      <th scope="row" className="font-semibold">
        <Link to={`/maquinas/${plan.machineId}`} className="underline-offset-4 hover:underline">
          {plan.machineCode}
        </Link>
      </th>
      <td>
        {plan.name}, {describeInterval(plan)}
        {onEdit && (
          <button
            type="button"
            aria-label={`Editar ${plan.name} de ${plan.machineCode}`}
            className="ml-2 cursor-pointer font-semibold text-primary underline underline-offset-4"
            onClick={onEdit}
          >
            Editar
          </button>
        )}
      </td>
      <td>
        <span className={`inline-block rounded px-2.5 py-0.5 text-[15px] font-semibold ${badge}`}>{label}</span>
      </td>
      <td>
        <span className="flex flex-col gap-1.5">
          <span>{describeDue(plan)}</span>
          <span aria-hidden="true" className="block h-2 overflow-hidden rounded bg-border">
            <span className={`block h-2 rounded ${bar}`} style={{ width: `${Math.min(plan.progressPct, 100)}%` }} />
          </span>
        </span>
      </td>
    </tr>
  )
}
