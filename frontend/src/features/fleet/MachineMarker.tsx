import { divIcon, type DivIcon } from 'leaflet'
import { Marker, Popup, Tooltip } from 'react-leaflet'
import { Link } from 'react-router'
import type { MachineStatus } from '@/api/types'
import { formatDateTime } from '@/lib/format'
import { MachineBadges } from './MachineBadges'
import { MachineActivity } from './MachineList'
import { MACHINE_TYPE_LABELS, statusInfo } from './status'

export function MachineMarker({ machine, updatedAt }: { machine: MachineStatus; updatedAt: number }) {
  if (!machine.location) {
    return null
  }
  const { latitude, longitude, measuredAt } = machine.location
  return (
    <Marker position={[latitude, longitude]} icon={markerIcon(machine)}>
      <Tooltip permanent direction="top" offset={[0, -14]}>
        {machine.machineCode}
      </Tooltip>
      <Popup>
        <div className="grid min-w-48 gap-1.5">
          <strong>
            {machine.machineCode} · {MACHINE_TYPE_LABELS[machine.machineType]}
          </strong>
          <MachineBadges machine={machine} />
          <MachineActivity machine={machine} updatedAt={updatedAt} />
          <span className="text-xs text-muted-foreground">Ubicación del {formatDateTime(measuredAt)}</span>
          <Link to={`/maquinas/${machine.machineId}`}>Ver recorrido y gráficos</Link>
        </div>
      </Popup>
    </Marker>
  )
}

const icons = new Map<string, DivIcon>()

/** Reutiliza los íconos: si cambian de referencia, Leaflet rehace el marcador en cada actualización. */
function markerIcon({ operationalStatus, connectivity }: MachineStatus): DivIcon {
  const offline = connectivity !== 'EN_LINEA'
  const key = `${operationalStatus}-${offline}`
  let icon = icons.get(key)
  if (!icon) {
    const { label, letter, color } = statusInfo(operationalStatus)
    const colors = offline
      ? `border: 3px dashed ${color}; background: white; color: ${color}`
      : `border: 2px solid white; background: ${color}; color: white`
    icon = divIcon({
      className: '',
      iconSize: [28, 28],
      html: `<span class="grid size-7 place-items-center rounded-full text-xs font-bold shadow-md" style="${colors}">
        <span aria-hidden="true">${letter}</span>
        <span class="sr-only">${label}${offline ? ', sin comunicación' : ''}</span>
      </span>`,
    })
    icons.set(key, icon)
  }
  return icon
}
