import type { MachineUsage, UsageReport } from '@/api/types'
import { useMediaQuery } from '@/lib/useMediaQuery'
import { describeArea, describeFuel, describeFuelPerHectare, describeIdle, formatHours } from './usageInfo'

const TITLE = 'Consumo y superficie'

const COLUMNS: { title: string; describe: (machine: MachineUsage) => string }[] = [
  { title: 'Motor encendido', describe: ({ usage }) => formatHours(usage.engineHours) },
  { title: 'Ralentí', describe: ({ usage }) => describeIdle(usage) },
  { title: 'Combustible', describe: ({ usage }) => describeFuel(usage) },
  { title: 'Superficie estimada', describe: describeArea },
  { title: 'Consumo por ha estimado', describe: describeFuelPerHectare },
]

export function UsageTable({ machines, totals }: UsageReport) {
  const narrow = useMediaQuery('(max-width: 639px)')

  return (
    <section aria-labelledby="usage-title" className="flex flex-col gap-4 rounded-lg bg-card p-5">
      <div className="flex flex-col gap-1">
        <h2 id="usage-title" className="text-xl leading-tight font-bold">
          {TITLE}
        </h2>
        <p className="text-muted-foreground">
          Las hectáreas se estiman con el recorrido y el ancho de labor. El consumo por ha solo cuenta lo hecho en
          órdenes de trabajo, así que puede no coincidir con dividir el combustible por la superficie.
        </p>
      </div>
      {narrow ? <UsageCards machines={machines} /> : <WideTable machines={machines} totals={totals} />}
    </section>
  )
}

function UsageCards({ machines }: Pick<UsageReport, 'machines'>) {
  return (
    <ul aria-label={TITLE} className="flex flex-col">
      {machines.map((machine) => (
        <li
          key={machine.machineId}
          className="flex flex-col gap-2 border-b py-4 first:pt-0 last:border-b-0 last:pb-0"
        >
          <h3 className="text-[17px] leading-tight font-semibold break-words">{machine.machineCode}</h3>
          <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1">
            {COLUMNS.map(({ title, describe }) => (
              <div key={title} className="contents">
                <dt className="text-muted-foreground">{title}</dt>
                <dd className="min-w-0 text-right break-words">{describe(machine)}</dd>
              </div>
            ))}
          </dl>
        </li>
      ))}
    </ul>
  )
}

function WideTable({ machines, totals }: Pick<UsageReport, 'machines' | 'totals'>) {
  return (
    <div className="overflow-x-auto" tabIndex={0} role="region" aria-label={TITLE}>
      <table className="w-full min-w-[820px] text-right tabular-nums">
        <thead>
          <tr className="border-b-2 border-foreground text-sm text-muted-foreground *:px-3 *:pb-2 *:font-semibold">
            <th scope="col" className="text-left">
              Máquina
            </th>
            {COLUMNS.map(({ title }) => (
              <th key={title} scope="col">
                {title}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {machines.map((machine) => (
            <tr key={machine.machineId} className="border-b align-top last:border-b-0 *:px-3 *:py-[11px]">
              <th scope="row" className="text-left font-semibold">
                {machine.machineCode}
              </th>
              {COLUMNS.map(({ title, describe }) => (
                <td key={title}>{describe(machine)}</td>
              ))}
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr className="border-t-2 border-foreground font-bold *:px-3 *:py-[11px]">
            <th scope="row" className="text-left">
              Total
            </th>
            <td>{formatHours(totals.engineHours)}</td>
            <td>{describeIdle(totals)}</td>
            <td>{describeFuel(totals)}</td>
            <td colSpan={2} />
          </tr>
        </tfoot>
      </table>
    </div>
  )
}
