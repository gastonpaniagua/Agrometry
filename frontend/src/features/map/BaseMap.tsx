import 'leaflet/dist/leaflet.css'
import { latLngBounds, type ControlPosition, type LatLngTuple } from 'leaflet'
import { useEffect, useEffectEvent, useState, type ReactNode } from 'react'
import {
  AttributionControl,
  MapContainer,
  Pane,
  Polygon,
  TileLayer,
  Tooltip,
  useMap,
  useMapEvents,
  ZoomControl,
} from 'react-leaflet'
import type { Field } from '@/api/types'
import { formatNumber } from '@/lib/format'
import { fieldRings } from './geometry'

const CORDOBA: LatLngTuple = [-32.9, -63.3]
const MAX_FOCUS_ZOOM = 16
const FIELD_LABEL_ZOOM = 14
const FIELD_LABEL_PANE = 'field-labels'

interface Props {
  fields: Field[]
  zoomPosition?: ControlPosition
  onFieldSelect?: (field: Field) => void
  children: ReactNode
}

/** Imagen satelital con los lotes de la organización; ocupa todo su contenedor y cada pantalla agrega sus capas. */
export function BaseMap({ fields, zoomPosition = 'topright', onFieldSelect, children }: Props) {
  return (
    <MapContainer
      center={CORDOBA}
      zoom={7}
      zoomControl={false}
      attributionControl={false}
      className="absolute! inset-0"
    >
      <AttributionControl position="bottomleft" prefix={false} />
      <ZoomControl position={zoomPosition} zoomInTitle="Acercar" zoomOutTitle="Alejar" />
      <TileLayer
        url="https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
        attribution="Imágenes &copy; Esri, Maxar, Earthstar Geographics"
        maxNativeZoom={17}
        maxZoom={19}
      />
      {/* Entre los lotes y los marcadores: el nombre del lote no debe tapar a las máquinas. */}
      <Pane name={FIELD_LABEL_PANE} style={{ zIndex: 450 }} />
      <FieldLayer fields={fields} onSelect={onFieldSelect} />
      <ResizeObserverController />
      {children}
    </MapContainer>
  )
}

interface FieldLayerProps {
  fields: Field[]
  onSelect?: (field: Field) => void
}

function FieldLayer({ fields, onSelect }: FieldLayerProps) {
  const map = useMap()
  const [zoom, setZoom] = useState(() => map.getZoom())
  useMapEvents({ zoomend: () => setZoom(map.getZoom()) })
  // De lejos los nombres se superponen: ahí aparecen solo al pasar el mouse.
  const labelled = zoom >= FIELD_LABEL_ZOOM

  return fields.map((field) => {
    const crop = field.currentCrop ? `, ${field.currentCrop.toLowerCase()}` : ''
    return (
      <Polygon
        key={field.id}
        positions={fieldRings(field)}
        pathOptions={{ color: '#ffffff', weight: 3, fillColor: '#6f8f3c', fillOpacity: 0.35 }}
        eventHandlers={onSelect && { click: () => onSelect(field) }}
      >
        {labelled ? (
          <Tooltip key="label" pane={FIELD_LABEL_PANE} permanent direction="center" className="field-label">
            {field.name}
            {crop}
          </Tooltip>
        ) : (
          <Tooltip key="hover" sticky className="map-label">
            {field.establishmentName}, {field.name}
            {crop}, {formatNumber(field.areaHectares)} ha
          </Tooltip>
        )}
      </Polygon>
    )
  })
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
  /** Deja libre el espacio que tapan los botones de campo y la ficha de la máquina. */
  withPanel?: boolean
}

export function FitBounds({ points, trigger, ready, scrollIntoView = false, withPanel = false }: FitBoundsProps) {
  const map = useMap()

  const fit = useEffectEvent(() => {
    if (points.length > 0) {
      const wide = map.getSize().x >= 900
      map.fitBounds(latLngBounds(points), {
        maxZoom: MAX_FOCUS_ZOOM,
        paddingTopLeft: [32, withPanel ? 88 : 32],
        paddingBottomRight: withPanel ? (wide ? [368, 32] : [32, 340]) : [32, 32],
      })
    }
    // En pantallas chicas el mapa puede quedar fuera de la vista.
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
