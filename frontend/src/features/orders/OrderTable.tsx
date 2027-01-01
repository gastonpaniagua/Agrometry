import type { ReactNode } from 'react'
import type { WorkOrder } from '@/api/types'
import { useMediaQuery } from '@/lib/useMediaQuery'
import { orderPlace, orderTitle } from './orderInfo'

export interface OrderColumn {
  title: string
  render: (order: WorkOrder) => ReactNode
}

interface Props {
  label: string
  orders: WorkOrder[]
  /** Van después de la tarea y el lugar. */
  columns: OrderColumn[]
  renderActions?: (order: WorkOrder) => ReactNode
}

/** Tabla en pantallas anchas; en el celular, una ficha por orden para no tener que desplazarse de costado. */
export function OrderTable({ label, orders, columns, renderActions }: Props) {
  const narrow = useMediaQuery('(max-width: 639px)')

  if (narrow) {
    return (
      <ul aria-label={label} className="flex flex-col">
        {orders.map((order) => (
          <li key={order.id} className="flex flex-col gap-2 border-b py-4 first:pt-0 last:border-b-0 last:pb-0">
            <h3 className="text-[17px] leading-tight font-semibold">{orderTitle(order)}</h3>
            <span>{orderPlace(order)}</span>
            <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1">
              {columns.map(({ title, render }) => (
                <div key={title} className="contents">
                  <dt className="text-muted-foreground">{title}</dt>
                  <dd className="min-w-0 break-words">{render(order)}</dd>
                </div>
              ))}
            </dl>
            {renderActions?.(order)}
          </li>
        ))}
      </ul>
    )
  }

  return (
    <div className="overflow-x-auto" tabIndex={0} role="region" aria-label={label}>
      <table className="w-full min-w-[760px] text-left">
        <thead>
          <tr className="border-b-2 border-foreground text-sm text-muted-foreground *:px-3 *:pb-2 *:font-semibold">
            <th scope="col">Tarea</th>
            <th scope="col">Dónde</th>
            {columns.map(({ title }) => (
              <th key={title} scope="col">
                {title}
              </th>
            ))}
            {renderActions && (
              <th scope="col">
                <span className="sr-only">Acciones</span>
              </th>
            )}
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => (
            <tr key={order.id} className="border-b align-top last:border-b-0 *:px-3 *:py-[11px]">
              <th scope="row" className="font-semibold">
                {orderTitle(order)}
              </th>
              <td>{orderPlace(order)}</td>
              {columns.map(({ title, render }) => (
                <td key={title}>{render(order)}</td>
              ))}
              {renderActions && <td>{renderActions(order)}</td>}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
