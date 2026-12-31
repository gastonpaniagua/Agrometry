import 'leaflet/dist/leaflet.css'
import { divIcon, latLngBounds, type DivIcon, type LatLngTuple } from 'leaflet'
import { useEffect, useEffectEvent } from 'react'
import { MapContainer, Marker, Polygon, Popup, TileLayer, Tooltip, useMap } from 'react-leaflet'
import type { Field, MachineStatus } from '@/api/types'
import { formatDateTime, formatNumber } from '@/lib/format'
import { MachineBadges } from './MachineBadges'
import { MachineActivity } from './MachineList'
import { fieldRings, focusPoints, type MapFocus } from './mapFocus'
import { MACHINE_TYPE_LABELS, STATUS_INFO, STATUSES, statusInfo } from './status'

const CORDOBA: LatLngTuple = [-32.9, -63.3]
const MAX_FOCUS_ZOOM = 15

interface Props {
  fields: Field[]
  machines: MachineStatus[]
  updatedAt: number
  focus: MapFocus
  /** Evita encuadrar el mapa antes de tener los lotes. */
  ready: boolean
}

export function FleetMap({ fields, machines, updatedAt, focus, ready }: Props) {
  return (
    <div className="flex h-full min-h-0 flex-col overflow-hidden rounded-xl bg-card ring-1 ring-foreground/10">
      <MapContainer center={CORDOBA} zoom={7} className="min-h-96 flex-1">
        <TileLayer
          url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
          maxZoom={19}
        />
        {fields.map((field) => (
          <Polygon
            key={field.id}
            positions={fieldRings(field)}
            pathOptions={{ color: '#3f6212', weight: 2, fillColor: '#84cc16', fillOpacity: 0.15 }}
          >
            <Tooltip sticky>
              {field.establishmentName}, {field.name}
              {field.currentCrop && ` · ${field.currentCrop}`} · {formatNumber(field.areaHectares)} ha
            </Tooltip>
          </Polygon>
        ))}
        {machines.map((machine) => (
          <MachineMarker key={machine.machineId} machine={machine} updatedAt={updatedAt} />
        ))}
        <MapFocusController focus={focus} fields={fields} machines={machines} ready={ready} />
      </MapContainer>
      <ul aria-label="Referencias del mapa" className="flex flex-wrap gap-x-4 gap-y-1 border-t px-3 py-2 text-xs">
        {STATUSES.map((status) => (
          <li key={status} className="flex items-center gap-1.5">
            <span
              className="grid size-4 place-items-center rounded-full text-[0.625rem] font-bold text-white"
              style={{ backgroundColor: STATUS_INFO[status].color }}
              aria-hidden="true"
            >
              {STATUS_INFO[status].letter}
            </span>
            {STATUS_INFO[status].label}
          </li>
        ))}
        <li className="flex items-center gap-1.5">
          <span className="size-4 rounded-full border-2 border-dashed border-foreground" aria-hidden="true" />
          Sin comunicación
        </li>
      </ul>
    </div>
  )
}

function MachineMarker({ machine, updatedAt }: { machine: MachineStatus; updatedAt: number }) {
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

function MapFocusController({ focus, fields, machines, ready }: Omit<Props, 'updatedAt'>) {
  const map = useMap()

  const applyFocus = useEffectEvent(() => {
    const points = focusPoints(focus, fields, machines)
    if (points.length > 0) {
      map.fitBounds(latLngBounds(points), { maxZoom: MAX_FOCUS_ZOOM, padding: [32, 32] })
    }
    // En pantallas chicas el mapa queda debajo del listado.
    if (focus.kind === 'machine') {
      map.getContainer().scrollIntoView({ block: 'nearest', behavior: 'smooth' })
    }
  })

  // Depende solo del foco elegido: las posiciones nuevas no deben mover el mapa que está mirando el usuario.
  useEffect(() => {
    if (ready) {
      applyFocus()
    }
  }, [focus, ready])

  useEffect(() => {
    const observer = new ResizeObserver(() => map.invalidateSize())
    observer.observe(map.getContainer())
    return () => observer.disconnect()
  }, [map])

  return null
}
