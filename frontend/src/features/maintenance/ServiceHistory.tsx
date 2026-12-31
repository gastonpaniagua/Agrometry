import { useInfiniteQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { maintenanceRecordsQuery } from '@/api/queries'
import type { MaintenanceRecord } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { formatDate, formatNumber, formatPrecise } from '@/lib/format'

/** Sin máquina, muestra los servicios de toda la flota. */
export function ServiceHistory({ machineId = '' }: { machineId?: string }) {
  const history = useInfiniteQuery(maintenanceRecordsQuery(machineId))
  const records = history.data?.pages.flatMap(({ content }) => content)

  return (
    <section aria-labelledby="services-title" className="flex flex-col gap-4 rounded-lg bg-card p-5">
      <h2 id="services-title" className="text-xl leading-tight font-bold">
        Servicios realizados
      </h2>
      {history.isError && <Warning>No se pudieron cargar los servicios: {history.error.message}.</Warning>}
      {history.isPending && <Skeleton className="h-40" />}
      {records?.length === 0 && <p className="text-muted-foreground">Todavía no hay servicios registrados.</p>}
      {records && records.length > 0 && (
        <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Tabla de servicios realizados">
          <table className="w-full min-w-[760px] text-left">
            <thead>
              <tr className="border-b-2 border-foreground text-sm text-muted-foreground *:px-3 *:pb-2 *:font-semibold">
                {!machineId && <th scope="col">Máquina</th>}
                <th scope="col">Trabajo</th>
                <th scope="col">Tipo</th>
                <th scope="col">Fecha</th>
                <th scope="col" className="text-right">
                  Horómetro
                </th>
                <th scope="col" className="text-right">
                  Costo
                </th>
              </tr>
            </thead>
            <tbody>
              {records.map((record) => (
                <ServiceRow key={record.id} record={record} showMachine={!machineId} />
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

function ServiceRow({ record, showMachine }: { record: MaintenanceRecord; showMachine: boolean }) {
  return (
    <tr className="border-b align-top last:border-b-0 *:px-3 *:py-[11px]">
      {showMachine && (
        <th scope="row" className="font-semibold">
          <Link to={`/maquinas/${record.machineId}`} className="underline-offset-4 hover:underline">
            {record.machineCode}
          </Link>
        </th>
      )}
      <td>
        {record.description}
        {record.parts && <span className="block text-[15px] text-muted-foreground">{record.parts}</span>}
      </td>
      <td>{record.type === 'PREVENTIVO' ? 'Preventivo' : 'Correctivo'}</td>
      <td>{formatDate(record.serviceDate)}</td>
      <td className="text-right tabular-nums">{formatNumber(record.engineHours)} h</td>
      <td className="text-right tabular-nums">
        {record.cost === null ? 'Sin dato' : `${record.currency} ${formatPrecise(record.cost)}`}
      </td>
    </tr>
  )
}
