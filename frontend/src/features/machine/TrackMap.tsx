import { latLng, type LatLng, type LatLngTuple } from 'leaflet'
import { useMemo, useState } from 'react'
import { CircleMarker, Pane, Polyline, Tooltip } from 'react-leaflet'
import type { Alert, Field, MachineStatus, TrackPoint } from '@/api/types'
import { MachineMarker } from '@/features/fleet/MachineMarker'
import { statusInfo } from '@/features/fleet/status'
import { BaseMap, FitBounds } from '@/features/map/BaseMap'
import { StatusLegend } from '@/features/map/StatusLegend'
import { formatDateTime, formatNumber } from '@/lib/format'
import { trackLines } from './trackLines'

const position = ({ latitude, longitude }: TrackPoint): LatLngTuple => [latitude, longitude]

interface Props {
  className: string
  fields: Field[]
  track: TrackPoint[]
  /** Se omite al mirar un día pasado, cuando la posición actual no corresponde al recorrido. */
  machine: MachineStatus | null
  alerts: Alert[]
  range: string
  ready: boolean
}

export function TrackMap({ className, fields, track, machine, alerts, range, ready }: Props) {
  const lines = useMemo(() => trackLines(track), [track])
  const start = track.at(0)
  const end = track.at(-1)
  const points = track.map(position)
  if (points.length === 0 && machine?.location) {
    points.push([machine.location.latitude, machine.location.longitude])
  }

  return (
    <section
      aria-label="Recorrido"
      className={`relative isolate min-h-[470px] overflow-hidden rounded-lg bg-land ${className}`}
    >
      <BaseMap fields={fields}>
        {/* Borde blanco debajo de todas las líneas, para que se distingan sobre la imagen satelital. */}
        {lines.map((line) => (
          <Polyline
            key={line[0].measuredAt}
            positions={line.map(position)}
            pathOptions={{ color: '#ffffff', weight: 11 }}
            interactive={false}
          />
        ))}
        <Pane name="track" style={{ zIndex: 450 }}>
          {lines.map((line) => (
            <TrackLine key={line[0].measuredAt} line={line} />
          ))}
        </Pane>
        {start && <TrackEnd point={start} label="Inicio" />}
        {end && !machine && <TrackEnd point={end} label="Fin" />}
        {machine && <MachineMarker machine={machine} alerts={alerts} selected />}
        <FitBounds points={points} trigger={range} ready={ready} />
      </BaseMap>
      <StatusLegend />
    </section>
  )
}

function TrackEnd({ point, label }: { point: TrackPoint; label: string }) {
  return (
    <CircleMarker
      center={position(point)}
      radius={6}
      pathOptions={{ color: '#16241b', weight: 2, fillColor: '#ffffff', fillOpacity: 1 }}
    >
      <Tooltip className="map-label">
        {label}: {formatDateTime(point.measuredAt)}
      </Tooltip>
    </CircleMarker>
  )
}

function TrackLine({ line }: { line: TrackPoint[] }) {
  const [hovered, setHovered] = useState(line[0])
  // Todos los puntos comparten el estado del primero, salvo el que une con la línea siguiente.
  const { label, color } = statusInfo(line[0].operationalStatus)

  return (
    <Polyline
      positions={line.map(position)}
      pathOptions={{ color, weight: 6 }}
      eventHandlers={{ mousemove: ({ latlng }) => setHovered(nearestPoint(line, latlng)) }}
    >
      <Tooltip sticky className="map-label">
        {label}
        {hovered.speedKmh != null && `, ${formatNumber(hovered.speedKmh)} km/h`}
        <br />
        {formatDateTime(hovered.measuredAt)}
      </Tooltip>
    </Polyline>
  )
}

function nearestPoint(line: TrackPoint[], target: LatLng): TrackPoint {
  let nearest = line[0]
  let shortest = Infinity
  for (const point of line) {
    const distance = target.distanceTo(latLng(point.latitude, point.longitude))
    if (distance < shortest) {
      shortest = distance
      nearest = point
    }
  }
  return nearest
}
