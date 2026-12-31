import { divIcon, type DivIcon } from 'leaflet'
import { Marker, Tooltip } from 'react-leaflet'
import type { Alert, AlertSeverity, MachineStatus } from '@/api/types'
import { ALERT_SEVERITY_LABELS, machineAlerts, worstSeverity } from '@/features/alerts/alertInfo'
import { ALERT_BADGE_CLASSES } from '@/features/map/alertBadge'
import { useMediaQuery } from '@/lib/useMediaQuery'
import { statusInfo } from './status'

interface Props {
  machine: MachineStatus
  /** Alertas activas de toda la flota o solo de esta máquina. */
  alerts: Alert[]
  selected?: boolean
  onSelect?: (machineId: string) => void
}

export function MachineMarker({ machine, alerts, selected = false, onSelect }: Props) {
  // Al costado, en el celular el nombre se corta contra el borde del mapa.
  const labelBelow = useMediaQuery('(max-width: 639px)')
  if (!machine.location) {
    return null
  }
  const { latitude, longitude } = machine.location
  const severity = worstSeverity(machineAlerts(alerts.filter(({ machineId }) => machineId === machine.machineId)))
  return (
    <Marker
      position={[latitude, longitude]}
      icon={markerIcon(machine, severity, selected)}
      zIndexOffset={(severity ? SEVERITY_Z_INDEX[severity] : 0) + (selected ? SELECTED_Z_INDEX : 0)}
      interactive={onSelect !== undefined}
      keyboard={onSelect !== undefined}
      eventHandlers={onSelect && { click: () => onSelect(machine.machineId) }}
    >
      <Tooltip
        key={labelBelow ? 'below' : 'right'}
        permanent
        direction={labelBelow ? 'bottom' : 'right'}
        offset={labelBelow ? [0, 26] : [26, 0]}
        className="map-label"
      >
        {machine.machineCode}
      </Tooltip>
    </Marker>
  )
}

/** Con el mapa alejado los marcadores se superponen: arriba queda el elegido y después lo más grave. */
const SELECTED_Z_INDEX = 40_000
const SEVERITY_Z_INDEX: Record<AlertSeverity, number> = { CRITICA: 20_000, ADVERTENCIA: 10_000 }

const icons = new Map<string, DivIcon>()

/** Reutiliza los íconos: si cambian de referencia, Leaflet rehace el marcador en cada actualización. */
function markerIcon(
  { operationalStatus, connectivity }: MachineStatus,
  severity: AlertSeverity | null,
  selected: boolean,
): DivIcon {
  const offline = connectivity !== 'EN_LINEA'
  const key = `${operationalStatus}-${offline}-${severity}-${selected}`
  let icon = icons.get(key)
  if (!icon) {
    const { label, letter, color } = statusInfo(operationalStatus)
    const colors = offline
      ? `border: 4px dashed ${color}; background: white; color: ${color}`
      : `border: 3px solid white; background: ${color}; color: white`
    const shadow = selected ? '0 0 0 5px var(--highlight)' : '0 2px 6px rgba(0, 0, 0, 0.4)'
    const alertBadge = severity
      ? `<span aria-hidden="true" class="absolute -top-2 -right-2 ${ALERT_BADGE_CLASSES[severity]}">!</span>`
      : ''
    icon = divIcon({
      className: '',
      iconSize: [44, 44],
      html: `<span class="relative grid size-11 place-items-center rounded-full text-[19px] font-bold" style="${colors}; box-shadow: ${shadow}">
        <span aria-hidden="true">${letter}</span>
        <span class="sr-only">${label}${offline ? ', sin comunicación' : ''}${severity ? `, ${ALERT_SEVERITY_LABELS[severity].toLowerCase()}` : ''}</span>
        ${alertBadge}
      </span>`,
    })
    icons.set(key, icon)
  }
  return icon
}
