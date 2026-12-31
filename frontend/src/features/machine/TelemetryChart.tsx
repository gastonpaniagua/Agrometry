import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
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
}

export function TelemetryChart({ title, unit, series, rows, from, to, domain }: Props) {
  const hasData = rows.some((row) => series.some(({ key }) => row[key] !== null))

  return (
    <figure className="rounded-xl bg-card p-3 ring-1 ring-foreground/10">
      <figcaption className="mb-2 flex flex-wrap items-baseline justify-between gap-2 text-sm">
        <span>
          <span className="font-medium">{title}</span> <span className="text-muted-foreground">({unit})</span>
        </span>
        {series.length > 1 && (
          <span className="flex gap-3 text-xs">
            {series.map(({ key, label, color }) => (
              <span key={key} className="flex items-center gap-1.5">
                <span className="h-0.5 w-4" style={{ backgroundColor: color }} aria-hidden="true" />
                {label}
              </span>
            ))}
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
              tick={{ fontSize: 11, fill: 'var(--muted-foreground)' }}
              tickLine={false}
              stroke="var(--border)"
            />
            <YAxis
              width={44}
              domain={domain ?? ['auto', 'auto']}
              tickFormatter={formatNumber}
              tick={{ fontSize: 11, fill: 'var(--muted-foreground)' }}
              tickLine={false}
              axisLine={false}
            />
            <Tooltip
              labelFormatter={(time) => formatTime(Number(time))}
              formatter={(value) => `${formatNumber(Number(value))} ${unit}`}
              itemStyle={{ color: 'var(--foreground)' }}
              contentStyle={{ borderRadius: 8, borderColor: 'var(--border)', fontSize: 12 }}
              isAnimationActive={false}
            />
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
        <p className="grid h-[180px] place-items-center text-sm text-muted-foreground">
          Sin datos de este sensor en el período
        </p>
      )}
    </figure>
  )
}
