import { polygon, type LatLngExpression, type PathOptions, type Polygon } from 'leaflet'
import '@geoman-io/leaflet-geoman-free'
import '@geoman-io/leaflet-geoman-free/dist/leaflet-geoman.css'
import { useEffect, useEffectEvent, useState } from 'react'
import { useMap } from 'react-leaflet'
import type { FieldBoundary } from '@/api/types'
import { boundaryRings } from '@/features/map/geometry'

const OUTLINE: PathOptions = { color: '#f5c518', weight: 4, fillColor: '#f5c518', fillOpacity: 0.15 }
const SNAP_DISTANCE_PX = 15
/** Unos 11 mm: así un punto pegado al lote vecino conserva la misma coordenada. */
const COORDINATE_DECIMALS = 7

interface Props {
  /** null mientras no hay un límite: el mapa queda en modo dibujo. */
  boundary: FieldBoundary | null
  onChange: (boundary: FieldBoundary) => void
}

/** Capa del mapa para marcar el límite de un lote y después corregir sus puntos. */
export function FieldDrawing({ boundary, onChange }: Props) {
  return boundary ? (
    <OutlineEditor initialBoundary={boundary} onChange={onChange} />
  ) : (
    <OutlineDrawer onDrawn={onChange} />
  )
}

function OutlineDrawer({ onDrawn }: { onDrawn: (boundary: FieldBoundary) => void }) {
  const map = useMap()
  const handleDrawn = useEffectEvent(onDrawn)

  useEffect(() => {
    const finish = ({ layer }: { layer: unknown }) => {
      const outline = layer as Polygon
      outline.remove()
      handleDrawn(toBoundary(outline))
    }
    map.pm.setLang('es')
    map.on('pm:create', finish)
    map.pm.enableDraw('Polygon', {
      allowSelfIntersection: false,
      snappable: true,
      snapDistance: SNAP_DISTANCE_PX,
      templineStyle: OUTLINE,
      hintlineStyle: { ...OUTLINE, dashArray: '6 8' },
      pathOptions: OUTLINE,
    })
    return () => {
      map.off('pm:create', finish)
      map.pm.disableDraw()
    }
  }, [map])

  return null
}

interface OutlineEditorProps {
  initialBoundary: FieldBoundary
  onChange: (boundary: FieldBoundary) => void
}

/** Geoman modifica la capa por su cuenta, por eso el límite recibido solo se usa al empezar. */
function OutlineEditor({ initialBoundary, onChange }: OutlineEditorProps) {
  const map = useMap()
  const [initialRings] = useState<LatLngExpression[][]>(() => boundaryRings(initialBoundary))
  const handleChange = useEffectEvent(onChange)

  useEffect(() => {
    const outline = polygon(initialRings, OUTLINE).addTo(map)
    const report = () => handleChange(toBoundary(outline))
    outline.on('pm:edit', report)
    outline.on('pm:vertexadded', report)
    outline.pm.enable({
      allowSelfIntersection: false,
      snappable: true,
      snapDistance: SNAP_DISTANCE_PX,
      removeLayerBelowMinVertexCount: false,
    })
    return () => {
      outline.pm.disable()
      outline.remove()
    }
  }, [map, initialRings])

  return null
}

const toBoundary = (outline: Polygon) => outline.toGeoJSON(COORDINATE_DECIMALS).geometry as FieldBoundary
