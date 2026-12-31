import { CartesianGrid, Line, LineChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { formatNumber, formatShortTime, formatTime } from '@/lib/format'
import { timeTicks, type ChartRow } from './chartData'

export interface ChartSeries {
  key: Exclude<keyof ChartRow, 'time'>
  label: string
  color: string
}

interface Props {
  title: string
  unit: string
  series: ChartSeries[]
  rows: ChartRow[]
  from: number
  to: number
  domain?: [number, number]
  /** Límite de la regla de alerta. */
  limit?: number | null
}

export function TelemetryChart({ title, unit, series, rows, from, to, domain, limit }: Props) {
  const mainKey = series[series.length - 1].key
  const last = rows.findLast((row) => row[mainKey] !== null)
  const hasData = rows.some((row) => series.some(({ key }) => row[key] !== null))

  return (
    <figure className="min-w-0 rounded-lg bg-card p-5">
      <figcaption className="mb-2.5">
        <span className="flex flex-wrap items-baseline justify-between gap-x-3">
          <span className="text-lg font-bold">
            {title} ({unit})
          </span>
          {last && (
            <span className="text-sm text-muted-foreground">
              <strong className="text-xl text-foreground tabular-nums">
                {formatNumber(last[mainKey] ?? 0)} {unit}
              </strong>{' '}
              a las {formatShortTime(last.time)}
            </span>
          )}
        </span>
        {(series.length > 1 || limit != null) && (
          <span className="flex flex-wrap gap-x-3 text-sm">
            {series.map(({ key, label, color }) => (
              <span key={key} className="flex items-center gap-1.5">
                <span className="h-0.5 w-4" style={{ backgroundColor: color }} aria-hidden="true" />
                {label}
              </span>
            ))}
            {limit != null && (
              <span className="flex items-center gap-1.5">
                <span className="w-4 border-t-2 border-dashed border-[#c81e1e]" aria-hidden="true" />
                Límite
              </span>
            )}
          </span>
        )}
      </figcaption>
      {hasData ? (
        <ResponsiveContainer width="100%" height={180}>
          <LineChart data={rows} syncId="telemetry" syncMethod="value" margin={{ top: 4, right: 12, bottom: 0, left: 0 }}>
            <CartesianGrid vertical={false} stroke="var(--border)" />
            <XAxis
              dataKey="time"
              type="number"
              domain={[from, to]}
              ticks={timeTicks(from, to)}
              tickFormatter={formatShortTime}
              tick={{ fontSize: 13, fill: 'var(--muted-foreground)' }}
              tickLine={false}
              stroke="var(--border)"
            />
            <YAxis
              width={44}
              domain={domain ?? ['auto', 'auto']}
              tickFormatter={formatNumber}
              tick={{ fontSize: 13, fill: 'var(--muted-foreground)' }}
              tickLine={false}
              axisLine={false}
            />
            <Tooltip
              labelFormatter={(time) => formatTime(Number(time))}
              formatter={(value) => `${formatNumber(Number(value))} ${unit}`}
              itemStyle={{ color: 'var(--foreground)' }}
              contentStyle={{ borderRadius: 8, borderColor: 'var(--border)', fontSize: 14 }}
              isAnimationActive={false}
            />
            {limit != null && (
              <ReferenceLine
                y={limit}
                stroke="#c81e1e"
                strokeWidth={2}
                strokeDasharray="6 4"
                ifOverflow="extendDomain"
              />
            )}
            {series.map(({ key, label, color }) => (
              <Line
                key={key}
                dataKey={key}
                name={label}
                type="linear"
                stroke={color}
                strokeWidth={2}
                strokeLinecap="round"
                dot={false}
                activeDot={{ r: 4 }}
                isAnimationActive={false}
              />
            ))}
          </LineChart>
        </ResponsiveContainer>
      ) : (
        <p className="grid h-[180px] place-items-center text-muted-foreground">
          Sin datos de este sensor en el período
        </p>
      )}
    </figure>
  )
}
