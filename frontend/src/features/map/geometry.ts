import type { LatLngTuple } from 'leaflet'
import type { Field } from '@/api/types'

export const fieldRings = (field: Field): LatLngTuple[][] =>
  field.boundary.coordinates.map((ring) => ring.map(([longitude, latitude]) => [latitude, longitude]))
