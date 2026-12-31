import type { Alert, MachineStatus } from '@/api/types'
import { CONNECTION_LABELS, connectionOf } from '@/features/fleet/status'
import { formatElapsed } from '@/lib/format'
import { bySeverity, describeProblem, sensorAlerts, SEVERITY_CLASSES } from './alertInfo'

interface Props {
  machine: MachineStatus
  /** Alertas activas de esta máquina. */
  alerts: Alert[]
  updatedAt: number
}

/** Avisos de una máquina: primero la falta de comunicación y después sus alertas, de más a menos grave. */
export function MachineNotices({ machine, alerts, updatedAt }: Props) {
  const connection = connectionOf(machine)
  const measured = sensorAlerts(alerts).toSorted(bySeverity)
  if (connection === 'EN_LINEA' && measured.length === 0) return null

  return (
    <ul className="grid gap-2 font-semibold *:rounded-md *:px-3 *:py-2.5">
      {connection === 'NUNCA' && <li className="bg-muted">{CONNECTION_LABELS.NUNCA}.</li>}
      {connection === 'SIN_COMUNICACION' && (
        <li className={SEVERITY_CLASSES.CRITICA}>
          Sin comunicación
          {machine.lastCommunicationAt && ` ${formatElapsed(machine.lastCommunicationAt, updatedAt)}`}. Se muestra lo
          último que informó.
        </li>
      )}
      {measured.map((alert) => (
        <li key={alert.id} className={SEVERITY_CLASSES[alert.severity]}>
          {describeProblem(alert, updatedAt)}
        </li>
      ))}
    </ul>
  )
}
