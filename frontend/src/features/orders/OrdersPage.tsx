import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import {
  currentUserQuery,
  establishmentsQuery,
  fieldsQuery,
  fleetOverviewQuery,
  machinesQuery,
  openWorkOrdersQuery,
  operatorsQuery,
} from '@/api/queries'
import type { WorkOrder } from '@/api/types'
import { canManageFleet, canOperateOrder } from '@/auth/permissions'
import { Page } from '@/components/Page'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { formatDate } from '@/lib/format'
import { ActiveOrders } from './ActiveOrders'
import { FinishedOrders } from './FinishedOrders'
import { OrderActions } from './OrderActions'
import { OrderForm } from './OrderForm'
import { OrderTable, type OrderColumn } from './OrderTable'

const PENDING_COLUMNS: OrderColumn[] = [
  { title: 'Máquina', render: ({ machineCode }) => machineCode },
  { title: 'Operador', render: ({ operatorName }) => operatorName },
  {
    title: 'Empieza',
    render: ({ plannedDate, notes }) => (
      <>
        {plannedDate ? formatDate(plannedDate) : 'Sin fecha'}
        {notes && <span className="block text-muted-foreground">{notes}</span>}
      </>
    ),
  },
]

export default function OrdersPage() {
  const [editing, setEditing] = useState<WorkOrder | 'new' | null>(null)
  const open = useQuery(openWorkOrdersQuery)
  const { data: user } = useQuery(currentUserQuery)
  const { data: overview, dataUpdatedAt } = useQuery(fleetOverviewQuery)
  const fields = useQuery(fieldsQuery)
  const establishments = useQuery(establishmentsQuery)
  const machines = useQuery(machinesQuery)
  const operators = useQuery(operatorsQuery)

  const canManage = canManageFleet(user)
  const canOperate = (order: WorkOrder) => canOperateOrder(user, order, operators.data ?? [])
  const pending = open.data?.filter(({ status }) => status === 'PENDIENTE') ?? []
  const active = open.data?.filter(({ status }) => status !== 'PENDIENTE') ?? []
  const referenceError = [fields, establishments, machines, operators].find(({ isError }) => isError)?.error
  const hasReferences = fields.data && establishments.data && machines.data && operators.data
  const missing = hasReferences && [
    establishments.data.length === 0 && 'un establecimiento',
    machines.data.length === 0 && 'una máquina',
    operators.data.length === 0 && 'un operador',
  ].filter(Boolean)

  return (
    <Page>
      <div className="flex flex-wrap items-center justify-between gap-x-8 gap-y-3">
        <h1 className="text-3xl leading-tight font-bold">Órdenes de trabajo</h1>
        {canManage && (
          <Button
            aria-expanded={editing === 'new'}
            disabled={!missing || missing.length > 0}
            onClick={() => setEditing('new')}
          >
            Nueva orden
          </Button>
        )}
      </div>
      {open.isError && <Warning>No se pudieron actualizar las órdenes: {open.error.message}.</Warning>}
      {referenceError && <Warning>No se pudieron cargar los datos de la flota: {referenceError.message}.</Warning>}
      {canManage && missing && missing.length > 0 && (
        <p className="text-muted-foreground">Para crear una orden falta cargar {missing.join(', ')}.</p>
      )}
      {editing && hasReferences && (
        <OrderForm
          key={editing === 'new' ? editing : editing.id}
          order={editing === 'new' ? null : editing}
          establishments={establishments.data}
          fields={fields.data}
          machines={machines.data}
          operators={operators.data}
          onClose={() => setEditing(null)}
        />
      )}
      {open.isPending && <Skeleton className="h-96" />}
      {open.data && (
        <>
          <ActiveOrders
            orders={active}
            fields={fields.data ?? []}
            machines={overview?.machines ?? []}
            canOperate={canOperate}
            canManage={canManage}
            now={dataUpdatedAt}
          />
          <section aria-labelledby="pending-title" className="flex flex-col gap-4 rounded-lg bg-card p-5">
            <h2 id="pending-title" className="text-xl leading-tight font-bold">
              Pendientes
            </h2>
            {pending.length === 0 ? (
              <p className="text-muted-foreground">No hay órdenes pendientes.</p>
            ) : (
              <OrderTable
                label="Órdenes pendientes"
                orders={pending}
                columns={PENDING_COLUMNS}
                renderActions={
                  canManage || pending.some(canOperate)
                    ? (order) => (
                        <OrderActions
                          order={order}
                          canOperate={canOperate(order)}
                          canManage={canManage}
                          onEdit={() => setEditing(order)}
                        />
                      )
                    : undefined
                }
              />
            )}
          </section>
        </>
      )}
      <FinishedOrders />
    </Page>
  )
}
