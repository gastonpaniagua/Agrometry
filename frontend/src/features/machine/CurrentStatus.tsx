import { Link } from 'react-router'
import type { Alert, Field, MachineStatus } from '@/api/types'
import { Detail } from '@/components/Detail'
import { MachineNotices } from '@/features/alerts/MachineNotices'
import { liveReading, reading, statusInfo } from '@/features/fleet/status'
import { describePlace } from '@/features/map/geometry'
import { formatElapsed } from '@/lib/format'

interface Props {
  machine: MachineStatus
  workingWidthM: number | null
  alerts: Alert[]
  fields: Field[]
  updatedAt: number
}

export function CurrentStatus({ machine, workingWidthM, alerts, fields, updatedAt }: Props) {
  const { label, color } = statusInfo(machine.operationalStatus)
  const measurement = machine.lastMeasurement
  const overheated = alerts.some(({ type }) => type === 'TEMPERATURA_MOTOR')

  return (
    <section
      aria-label="Estado actual"
      className="flex min-w-0 flex-col gap-4 rounded-lg bg-card p-5 lg:flex-[1_1_330px]"
    >
      <MachineNotices machine={machine} alerts={alerts} updatedAt={updatedAt} />
      {alerts.length > 0 && (
        <Link to="/alertas" className="w-fit font-semibold text-primary underline underline-offset-4">
          Ver en alertas
        </Link>
      )}
      <dl className="grid grid-cols-2 gap-x-4 gap-y-3.5">
        <Detail label={machine.connectivity === 'EN_LINEA' ? 'Estado' : 'Último estado'}>
          <span style={{ color }}>{label}</span>
        </Detail>
        <Detail label="Ubicación">{describePlace(machine.location, fields)}</Detail>
        <Detail label="Velocidad">{liveReading(machine, measurement?.speedKmh, 'km/h')}</Detail>
        <Detail label="Temp. de motor" className={overheated ? 'text-destructive' : ''}>
          {liveReading(machine, measurement?.engineTemperatureC, '°C')}
        </Detail>
        <Detail label="Combustible">{reading(measurement?.fuelLevelPct, '%')}</Detail>
        <Detail label="Ancho de labor">{reading(workingWidthM, 'm')}</Detail>
        <Detail label="Horómetro">{reading(measurement?.engineHours, 'h')}</Detail>
        <Detail label="Último mensaje">
          {machine.lastCommunicationAt ? formatElapsed(machine.lastCommunicationAt, updatedAt) : 'Ninguno'}
        </Detail>
      </dl>
    </section>
  )
}
