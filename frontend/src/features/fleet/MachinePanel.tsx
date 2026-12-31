import { useQuery } from '@tanstack/react-query'
import { machineQuery } from '@/api/queries'
import type { Alert, Field, MachineStatus } from '@/api/types'
import { ButtonLink } from '@/components/ButtonLink'
import { Detail } from '@/components/Detail'
import { MachineNotices } from '@/features/alerts/MachineNotices'
import { describePlace } from '@/features/map/geometry'
import { formatElapsed } from '@/lib/format'
import { liveReading, reading, statusInfo } from './status'

interface Props {
  machine: MachineStatus
  alerts: Alert[]
  fields: Field[]
  updatedAt: number
}

export function MachinePanel({ machine, alerts, fields, updatedAt }: Props) {
  const { data: details } = useQuery(machineQuery(machine.machineId))
  const { label, color } = statusInfo(machine.operationalStatus)
  const measurement = machine.lastMeasurement

  return (
    <section
      aria-label="Máquina elegida"
      className="absolute right-4 bottom-8 flex w-[336px] max-w-[calc(100%-2rem)] flex-col gap-3 rounded-lg bg-card p-[18px] shadow-[0_6px_24px_rgba(10,20,12,.35)] sm:bottom-4"
    >
      <div>
        <h2 className="text-2xl leading-tight font-bold break-words">{machine.machineCode}</h2>
        {details && (
          <p className="text-muted-foreground">
            {details.brand} {details.model}, {details.currentOperator?.operatorName ?? 'sin operador asignado'}
          </p>
        )}
      </div>
      <MachineNotices machine={machine} alerts={alerts} updatedAt={updatedAt} />
      <dl className="grid grid-cols-2 gap-x-4 gap-y-2.5">
        <Detail label={machine.connectivity === 'EN_LINEA' ? 'Estado' : 'Último estado'}>
          <span style={{ color }}>{label}</span>
        </Detail>
        <Detail label="Velocidad">{liveReading(machine, measurement?.speedKmh, 'km/h')}</Detail>
        <Detail label="Temp. de motor">{liveReading(machine, measurement?.engineTemperatureC, '°C')}</Detail>
        <Detail label="Combustible">{reading(measurement?.fuelLevelPct, '%')}</Detail>
      </dl>
      <p className="text-[15px] text-muted-foreground">
        {describePlace(machine.location, fields)}.
        {machine.lastCommunicationAt && ` Último mensaje ${formatElapsed(machine.lastCommunicationAt, updatedAt)}.`}
      </p>
      <ButtonLink to={`/maquinas/${machine.machineId}`}>Ver recorrido y gráficos</ButtonLink>
    </section>
  )
}
