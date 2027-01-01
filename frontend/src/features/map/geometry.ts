import type { LatLngTuple } from 'leaflet'
import type { Field, FieldBoundary, MachineStatus } from '@/api/types'

export const boundaryRings = ({ coordinates }: FieldBoundary): LatLngTuple[][] =>
  coordinates.map((ring) => ring.map(([longitude, latitude]) => [latitude, longitude]))

export const fieldRings = (field: Field): LatLngTuple[][] => boundaryRings(field.boundary)

/** Lote donde está la máquina según su última ubicación conocida. */
export function fieldAt(location: MachineStatus['location'], fields: Field[]): Field | undefined {
  return location ? fields.find((field) => contains(field, location.longitude, location.latitude)) : undefined
}

export function describePlace(location: MachineStatus['location'], fields: Field[]): string {
  if (!location) return 'Sin ubicación'
  const field = fieldAt(location, fields)
  return field ? `${field.establishmentName}, ${field.name}` : 'Fuera de los lotes'
}

/** Cuenta los cruces de una línea horizontal con todos los anillos, así un hueco interno queda afuera. */
function contains({ boundary }: Field, x: number, y: number): boolean {
  let inside = false
  for (const ring of boundary.coordinates) {
    for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
      const [xi, yi] = ring[i]
      const [xj, yj] = ring[j]
      if (yi > y !== yj > y && x < ((xj - xi) * (y - yi)) / (yj - yi) + xi) {
        inside = !inside
      }
    }
  }
  return inside
}
