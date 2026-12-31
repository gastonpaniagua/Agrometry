import 'leaflet/dist/leaflet.css'
import { latLngBounds, type LatLngTuple } from 'leaflet'
import { useEffect, useEffectEvent, type ReactNode } from 'react'
import { MapContainer, Polygon, TileLayer, Tooltip, useMap } from 'react-leaflet'
import type { Field } from '@/api/types'
import { formatNumber } from '@/lib/format'
import { fieldRings } from './geometry'

const CORDOBA: LatLngTuple = [-32.9, -63.3]
const MAX_FOCUS_ZOOM = 15

/** Mapa con los lotes de la organización; cada pantalla agrega sus capas. */
export function BaseMap({ fields, children }: { fields: Field[]; children: ReactNode }) {
  return (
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
      <ResizeObserverController />
      {children}
    </MapContainer>
  )
}

function ResizeObserverController() {
  const map = useMap()

  useEffect(() => {
    const observer = new ResizeObserver(() => map.invalidateSize())
    observer.observe(map.getContainer())
    return () => observer.disconnect()
  }, [map])

  return null
}

interface FitBoundsProps {
  points: LatLngTuple[]
  /** Encuadra solo cuando cambia: los datos nuevos no deben mover el mapa que está mirando el usuario. */
  trigger: unknown
  ready: boolean
  scrollIntoView?: boolean
}

export function FitBounds({ points, trigger, ready, scrollIntoView = false }: FitBoundsProps) {
  const map = useMap()

  const fit = useEffectEvent(() => {
    if (points.length > 0) {
      map.fitBounds(latLngBounds(points), { maxZoom: MAX_FOCUS_ZOOM, padding: [32, 32] })
    }
    // En pantallas chicas el mapa queda debajo del listado.
    if (scrollIntoView) {
      map.getContainer().scrollIntoView({ block: 'nearest', behavior: 'smooth' })
    }
  })

  useEffect(() => {
    if (ready) {
      fit()
    }
  }, [trigger, ready])

  return null
}
