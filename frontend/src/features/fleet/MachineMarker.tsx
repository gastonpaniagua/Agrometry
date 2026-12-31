import { divIcon, type DivIcon } from 'leaflet'
import { Marker, Popup, Tooltip } from 'react-leaflet'
import { Link } from 'react-router'
import type { Alert, AlertSeverity, MachineStatus } from '@/api/types'
import { ALERT_SEVERITY_LABELS, sensorAlerts } from '@/features/alerts/alertInfo'
import { ALERT_BADGE_CLASSES } from '@/features/map/alertBadge'
import { formatDateTime } from '@/lib/format'
import { MachineBadges } from './MachineBadges'
import { MachineActivity, MachineAlerts } from './MachineList'
import { MACHINE_TYPE_LABELS, statusInfo } from './status'

interface Props {
  machine: MachineStatus
  /** Alertas activas de toda la flota o solo de esta máquina. */
  alerts: Alert[]
  updatedAt: number
}

export function MachineMarker({ machine, alerts, updatedAt }: Props) {
  if (!machine.location) {
    return null
  }
  const { latitude, longitude, measuredAt } = machine.location
  const ownAlerts = alerts.filter(({ machineId }) => machineId === machine.machineId)
  const severity = worstSeverity(ownAlerts)
  return (
    <Marker
      position={[latitude, longitude]}
      icon={markerIcon(machine, severity)}
      zIndexOffset={severity ? SEVERITY_Z_INDEX[severity] : 0}
    >
      <Tooltip permanent direction="top" offset={[0, -14]}>
        {machine.machineCode}
      </Tooltip>
      <Popup>
        <div className="grid min-w-48 gap-1.5">
          <strong>
            {machine.machineCode} · {MACHINE_TYPE_LABELS[machine.machineType]}
          </strong>
          <MachineBadges machine={machine} />
          <MachineAlerts alerts={ownAlerts} />
          <MachineActivity machine={machine} updatedAt={updatedAt} />
          <span className="text-xs text-muted-foreground">Ubicación del {formatDateTime(measuredAt)}</span>
          <Link to={`/maquinas/${machine.machineId}`}>Ver recorrido y gráficos</Link>
        </div>
      </Popup>
    </Marker>
  )
}

/** Con el mapa alejado los marcadores se superponen: lo más grave queda arriba. */
const SEVERITY_Z_INDEX: Record<AlertSeverity, number> = { CRITICA: 20_000, ADVERTENCIA: 10_000 }

function worstSeverity(alerts: Alert[]): AlertSeverity | null {
  const measured = sensorAlerts(alerts)
  if (measured.length === 0) return null
  return measured.some(({ severity }) => severity === 'CRITICA') ? 'CRITICA' : 'ADVERTENCIA'
}

const icons = new Map<string, DivIcon>()

/** Reutiliza los íconos: si cambian de referencia, Leaflet rehace el marcador en cada actualización. */
function markerIcon({ operationalStatus, connectivity }: MachineStatus, severity: AlertSeverity | null): DivIcon {
  const offline = connectivity !== 'EN_LINEA'
  const key = `${operationalStatus}-${offline}-${severity}`
  let icon = icons.get(key)
  if (!icon) {
    const { label, letter, color } = statusInfo(operationalStatus)
    const colors = offline
      ? `border: 3px dashed ${color}; background: white; color: ${color}`
      : `border: 2px solid white; background: ${color}; color: white`
    const alertBadge = severity
      ? `<span aria-hidden="true" class="absolute -top-1.5 -right-1.5 ${ALERT_BADGE_CLASSES[severity]}">!</span>`
      : ''
    icon = divIcon({
      className: '',
      iconSize: [28, 28],
      html: `<span class="relative grid size-7 place-items-center rounded-full text-xs font-bold shadow-md" style="${colors}">
        <span aria-hidden="true">${letter}</span>
        <span class="sr-only">${label}${offline ? ', sin comunicación' : ''}${severity ? `, ${ALERT_SEVERITY_LABELS[severity].toLowerCase()}` : ''}</span>
        ${alertBadge}
      </span>`,
    })
    icons.set(key, icon)
  }
  return icon
}
