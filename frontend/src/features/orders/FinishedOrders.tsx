import { useInfiniteQuery } from '@tanstack/react-query'
import { finishedWorkOrdersQuery } from '@/api/queries'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { formatDay } from '@/lib/format'
import { describeFinishedArea } from './orderInfo'
import { OrderTable, type OrderColumn } from './OrderTable'

const COLUMNS: OrderColumn[] = [
  { title: 'Máquina', render: ({ machineCode }) => machineCode },
  { title: 'Terminó', render: ({ finishedAt }) => finishedAt && formatDay(finishedAt) },
  { title: 'Superficie estimada', render: describeFinishedArea },
]

export function FinishedOrders() {
  const history = useInfiniteQuery(finishedWorkOrdersQuery)
  const orders = history.data?.pages.flatMap(({ content }) => content)

  return (
    <section aria-labelledby="finished-title" className="flex flex-col gap-4 rounded-lg bg-card p-5">
      <h2 id="finished-title" className="text-xl leading-tight font-bold">
        Terminadas
      </h2>
      {history.isError && <Warning>No se pudieron cargar las órdenes terminadas: {history.error.message}.</Warning>}
      {history.isPending && <Skeleton className="h-28" />}
      {orders?.length === 0 && <p className="text-muted-foreground">Todavía no hay órdenes terminadas.</p>}
      {orders && orders.length > 0 && <OrderTable label="Órdenes terminadas" orders={orders} columns={COLUMNS} />}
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
