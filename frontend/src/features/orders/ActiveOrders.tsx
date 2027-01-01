import type { Field, MachineStatus, WorkOrder } from '@/api/types'
import { formatMoment, formatNumber } from '@/lib/format'
import { fieldShape } from './fieldShape'
import { OrderActions } from './OrderActions'
import { describeProgress, orderPlace, orderTitle } from './orderInfo'

interface Props {
  orders: WorkOrder[]
  fields: Field[]
  machines: MachineStatus[]
  canOperate: (order: WorkOrder) => boolean
  canManage: boolean
  now: number
}

export function ActiveOrders({ orders, fields, machines, canOperate, canManage, now }: Props) {
  const paused = orders.filter(({ status }) => status === 'PAUSADA').length
  const counts = [`${orders.length - paused} en curso`, paused > 0 && `${paused} ${paused === 1 ? 'pausada' : 'pausadas'}`]

  return (
    <section aria-labelledby="active-title" className="flex flex-col gap-3.5">
      <div className="flex flex-wrap items-baseline gap-x-5 gap-y-1">
        <h2 id="active-title" className="text-xl leading-tight font-bold">
          {counts.filter(Boolean).join(' y ')}
        </h2>
        {orders.length > 0 && (
          <span className="flex items-center gap-2 text-muted-foreground">
            <span aria-hidden="true" className="h-3 w-4 rounded-xs bg-[#d9b52c]" />
            Parte del lote ya hecha
          </span>
        )}
      </div>
      {orders.length === 0 ? (
        <p className="text-muted-foreground">No hay órdenes en curso.</p>
      ) : (
        <ul className="grid grid-cols-[repeat(auto-fit,minmax(min(300px,100%),1fr))] gap-4">
          {orders.map((order) => (
            <li key={order.id} className="flex">
              <OrderCard
                order={order}
                field={fields.find(({ id }) => id === order.fieldId)}
                machine={machines.find(({ machineId }) => machineId === order.machineId)}
                canOperate={canOperate(order)}
                canManage={canManage}
                now={now}
              />
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

interface CardProps {
  order: WorkOrder
  field: Field | undefined
  machine: MachineStatus | undefined
  canOperate: boolean
  canManage: boolean
  now: number
}

function OrderCard({ order, field, machine, canOperate, canManage, now }: CardProps) {
  const isPaused = order.status === 'PAUSADA'
  const offlineSince =
    !isPaused && machine?.connectivity === 'SIN_COMUNICACION' ? machine.lastCommunicationAt : null

  return (
    <article className="flex w-full flex-col overflow-hidden rounded-lg bg-card">
      <div className="relative h-32 bg-land sm:h-[190px]">
        {field && <FieldProgress field={field} progressPct={order.progressPct} />}
        {order.progressPct !== null && (
          <span className="absolute top-3 left-3 rounded-md bg-foreground px-3 py-1 text-xl font-bold text-white">
            {formatNumber(Math.round(order.progressPct))} %
          </span>
        )}
        {isPaused && (
          <span className="absolute top-3 right-3 rounded-md bg-highlight px-3 py-1 font-semibold">Pausada</span>
        )}
      </div>
      <div className="flex flex-1 flex-col gap-2 px-[18px] pt-4 pb-[18px]">
        <h3 className="text-[19px] leading-tight font-bold">{orderTitle(order)}</h3>
        <span>{orderPlace(order)}</span>
        <span className="text-muted-foreground">
          {order.machineCode}, {order.operatorName}
        </span>
        {order.notes && <span className="break-words text-muted-foreground">{order.notes}</span>}
        <div className="mt-auto flex flex-col gap-3">
          <span className="font-semibold">{describeProgress(order)}</span>
          {offlineSince && (
            <span className="font-semibold text-critical">Sin comunicación desde {formatMoment(offlineSince, now)}</span>
          )}
          <OrderActions order={order} canOperate={canOperate} canManage={canManage} />
        </div>
      </div>
    </article>
  )
}

function FieldProgress({ field, progressPct }: { field: Field; progressPct: number | null }) {
  const { path, donePath, viewBox } = fieldShape(field, progressPct ?? 0)
  const progress = progressPct === null ? '' : `: ${Math.round(progressPct)} % del lote hecho`
  return (
    <svg viewBox={viewBox} role="img" aria-label={`${field.name}${progress}`} className="absolute inset-0 size-full">
      <path d={path} fillRule="evenodd" fill="#4f7d45" />
      <path d={donePath} fillRule="evenodd" fill="#f5c518" fillOpacity={0.72} />
      <path d={path} fill="none" stroke="#ffffff" strokeWidth={3} vectorEffect="non-scaling-stroke" />
    </svg>
  )
}
