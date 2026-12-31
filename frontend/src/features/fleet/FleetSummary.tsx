import type { FleetOverview } from '@/api/types'
import { CONNECTION_LABELS, STATUS_INFO, STATUSES } from './status'

export function FleetSummary({ overview }: { overview: FleetOverview }) {
  return (
    <section aria-label="Resumen de la flota" className="grid gap-3 lg:grid-cols-2">
      <Group
        title={`Conectividad de ${overview.totalMachines} máquinas activas`}
        items={[
          { label: CONNECTION_LABELS.EN_LINEA, value: overview.byConnectivity.EN_LINEA },
          { label: CONNECTION_LABELS.SIN_COMUNICACION, value: overview.byConnectivity.SIN_COMUNICACION },
          { label: CONNECTION_LABELS.NUNCA, value: overview.neverConnected },
        ]}
      />
      <Group
        title="Último estado operativo conocido"
        items={STATUSES.map((status) => ({
          label: STATUS_INFO[status].label,
          color: STATUS_INFO[status].color,
          value: overview.byOperationalStatus[status],
        }))}
      />
    </section>
  )
}

interface SummaryItem {
  label: string
  value: number
  color?: string
}

function Group({ title, items }: { title: string; items: SummaryItem[] }) {
  return (
    <div className="rounded-xl bg-card p-3 ring-1 ring-foreground/10">
      <h2 className="mb-2 text-xs text-muted-foreground">{title}</h2>
      <dl className="flex flex-wrap gap-x-8 gap-y-2">
        {items.map(({ label, value, color }) => (
          <div key={label} className="flex flex-col-reverse">
            <dt className="flex items-center gap-1.5 text-sm">
              {color && <span className="size-2.5 rounded-full" style={{ backgroundColor: color }} />}
              {label}
            </dt>
            <dd className="text-2xl font-semibold tabular-nums">{value}</dd>
          </div>
        ))}
      </dl>
    </div>
  )
}
