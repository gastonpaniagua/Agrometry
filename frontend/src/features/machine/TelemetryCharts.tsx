import { useMemo, useState } from 'react'
import type { TelemetrySeries } from '@/api/types'
import { formatDateTime, formatNumber } from '@/lib/format'
import { chartRows } from './chartData'
import { TelemetryChart, type ChartSeries } from './TelemetryChart'

const MAIN_COLOR = '#166534'
const MAXIMUM_COLOR = '#b45309'

const CHARTS: { title: string; unit: string; series: ChartSeries[]; domain?: [number, number] }[] = [
  { title: 'Velocidad', unit: 'km/h', series: [{ key: 'speedKmh', label: 'Promedio', color: MAIN_COLOR }] },
  { title: 'Régimen del motor', unit: 'RPM', series: [{ key: 'engineRpm', label: 'Promedio', color: MAIN_COLOR }] },
  {
    title: 'Temperatura del motor',
    unit: '°C',
    // El promedio va último para quedar encima cuando las líneas coinciden.
    series: [
      { key: 'maxEngineTemperatureC', label: 'Máxima', color: MAXIMUM_COLOR },
      { key: 'engineTemperatureC', label: 'Promedio', color: MAIN_COLOR },
    ],
  },
  {
    title: 'Nivel de combustible',
    unit: '%',
    series: [{ key: 'fuelLevelPct', label: 'Promedio', color: MAIN_COLOR }],
    domain: [0, 100],
  },
]

interface Props {
  series: TelemetrySeries
  from: number
  to: number
  temperatureLimit: number | null
}

export function TelemetryCharts({ series, from, to, temperatureLimit }: Props) {
  const rows = useMemo(() => chartRows(series.points), [series.points])
  const [tableOpen, setTableOpen] = useState(false)

  return (
    <section aria-label="Gráficos" className="grid gap-5">
      <div className="grid gap-5 lg:grid-cols-2">
        {CHARTS.map((chart) => (
          <TelemetryChart
            key={chart.title}
            {...chart}
            rows={rows}
            from={from}
            to={to}
            limit={chart.series.some(({ key }) => key === 'engineTemperatureC') ? temperatureLimit : null}
          />
        ))}
      </div>
      <details
        className="rounded-lg bg-card px-5 py-4"
        onToggle={(event) => setTableOpen(event.currentTarget.open)}
      >
        <summary className="cursor-pointer font-semibold">Ver los datos en una tabla (un valor cada {series.intervalSeconds} s)</summary>
        {tableOpen && <SeriesTable series={series} />}
      </details>
    </section>
  )
}

const cell = (value: number | null) => (value === null ? '–' : formatNumber(value))

function SeriesTable({ series }: { series: TelemetrySeries }) {
  return (
    <div className="mt-3 max-h-80 overflow-auto">
      <table className="w-full text-right tabular-nums">
        <thead className="sticky top-0 bg-card">
          <tr>
            <th className="text-left">Desde</th>
            <th>km/h</th>
            <th>RPM</th>
            <th>°C promedio</th>
            <th>°C máxima</th>
            <th>Combustible %</th>
          </tr>
        </thead>
        <tbody>
          {series.points.map((point) => (
            <tr key={point.start} className="border-t">
              <td className="text-left whitespace-nowrap">{formatDateTime(point.start)}</td>
              <td>{cell(point.speedKmh)}</td>
              <td>{cell(point.engineRpm)}</td>
              <td>{cell(point.engineTemperatureC)}</td>
              <td>{cell(point.maxEngineTemperatureC)}</td>
              <td>{cell(point.fuelLevelPct)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
