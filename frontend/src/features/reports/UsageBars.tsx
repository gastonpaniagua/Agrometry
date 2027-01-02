import type { EngineUsage, MachineUsage } from '@/api/types'
import { STATUS_INFO } from '@/features/fleet/status'
import { formatHours } from './usageInfo'

const SEGMENTS = [
  { status: STATUS_INFO.TRABAJANDO, phrase: 'trabajando', hours: ({ workingHours }: EngineUsage) => workingHours },
  { status: STATUS_INFO.EN_TRANSPORTE, phrase: 'en transporte', hours: ({ transportHours }: EngineUsage) => transportHours },
  { status: STATUS_INFO.RALENTI, phrase: 'en ralentí', hours: ({ idleHours }: EngineUsage) => idleHours },
]

/** En un tramo más angosto el número no entra; queda en la descripción y al pasar el mouse. */
const MIN_LABELED_SHARE = 0.08

export function UsageBars({ machines }: { machines: MachineUsage[] }) {
  const longest = Math.max(...machines.map(({ usage }) => usage.engineHours))

  return (
    <section aria-labelledby="bars-title" className="flex flex-col gap-4 rounded-lg bg-card p-5">
      <div className="flex flex-wrap items-baseline justify-between gap-x-6 gap-y-2">
        <h2 id="bars-title" className="text-xl leading-tight font-bold">
          Horas con motor encendido
        </h2>
        <ul aria-label="Referencias" className="flex flex-wrap gap-x-[18px] gap-y-1 text-[15px]">
          {SEGMENTS.map(({ status }) => (
            <li key={status.label} className="flex items-center gap-[7px]">
              <span aria-hidden="true" className="size-3.5 rounded-[3px]" style={{ background: status.color }} />
              {status.label}
            </li>
          ))}
        </ul>
      </div>
      <ul aria-labelledby="bars-title" className="flex flex-col gap-3">
        {machines.map(({ machineId, machineCode, usage }) => (
          <li key={machineId} className="flex flex-col gap-x-4 gap-y-1 sm:flex-row sm:items-center">
            <span className="font-semibold break-words sm:w-44 sm:shrink-0">{machineCode}</span>
            {usage.engineHours === 0 ? (
              <span className="text-muted-foreground">Sin actividad</span>
            ) : (
              <UsageBar usage={usage} longest={longest} />
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}

function UsageBar({ usage, longest }: { usage: EngineUsage; longest: number }) {
  const segments = SEGMENTS.map(({ status, phrase, hours }) => ({ ...status, phrase, hours: hours(usage) })).filter(
    ({ hours }) => hours > 0,
  )
  const description = segments.map(({ phrase, hours }) => `${formatHours(hours)} ${phrase}`).join(', ')

  return (
    <div className="flex min-w-0 flex-1 items-center gap-2">
      {/* El ancho reservado es el del total, que va al final de la barra. */}
      <div
        role="img"
        aria-label={description}
        className="flex h-[26px] gap-0.5"
        style={{ width: `calc((100% - 64px) * ${usage.engineHours / longest})` }}
      >
        {segments.map(({ label, color, hours }) => (
          <span
            key={label}
            title={`${label}: ${formatHours(hours)}`}
            className="flex min-w-px basis-0 items-center justify-center overflow-hidden rounded-xs text-sm font-semibold text-white"
            style={{ flexGrow: hours, background: color }}
          >
            {hours / longest >= MIN_LABELED_SHARE && formatHours(hours).replace(' h', '')}
          </span>
        ))}
      </div>
      <span className="whitespace-nowrap tabular-nums">{formatHours(usage.engineHours)}</span>
    </div>
  )
}
