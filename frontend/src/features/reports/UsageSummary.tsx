import type { UsageReport } from '@/api/types'
import { engineShare, formatHours, formatLiters } from './usageInfo'

export function UsageSummary({ totals, machines }: UsageReport) {
  const measured = machines.filter(({ usage }) => usage.fuelLiters !== null).length

  return (
    <section aria-label="Resumen" className="rounded-lg bg-card p-5">
      <dl className="flex flex-wrap gap-x-8 gap-y-5">
        <Figure
          label="Trabajando"
          value={formatHours(totals.workingHours)}
          note={`${engineShare(totals.workingHours, totals)} del tiempo con motor encendido`}
        />
        <Figure
          label="En ralentí"
          value={formatHours(totals.idleHours)}
          note={`${engineShare(totals.idleHours, totals)} del tiempo con motor encendido`}
        />
        {totals.fuelLiters === null ? (
          <Figure label="Combustible" value="Sin dato" note="Ninguna máquina informó su consumo" />
        ) : (
          <Figure
            label="Combustible"
            value={formatLiters(totals.fuelLiters)}
            note={
              totals.fuelCoverage === 'PARCIAL'
                ? 'Solo lo medido: falta el consumo de una parte del tiempo'
                : measured === 1
                  ? 'De 1 máquina'
                  : `Entre ${measured} máquinas`
            }
          />
        )}
      </dl>
    </section>
  )
}

function Figure({ label, value, note }: { label: string; value: string; note: string }) {
  return (
    <div className="flex flex-[1_1_220px] flex-col gap-0.5">
      <dt className="text-muted-foreground">{label}</dt>
      <dd className="text-[34px] leading-[1.1] font-bold">{value}</dd>
      <dd className="text-muted-foreground">{note}</dd>
    </div>
  )
}
