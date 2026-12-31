import type { LatLngTuple } from 'leaflet'
import type { Field, MachineStatus } from '@/api/types'
import { fieldRings } from '@/features/map/geometry'

export type MapFocus = { kind: 'fleet' } | { kind: 'establishment'; id: string } | { kind: 'machine'; id: string }

const machinePosition = ({ location }: MachineStatus): LatLngTuple[] =>
  location ? [[location.latitude, location.longitude]] : []

export function focusPoints(focus: MapFocus, fields: Field[], machines: MachineStatus[]): LatLngTuple[] {
  switch (focus.kind) {
    case 'machine':
      return machines.filter((machine) => machine.machineId === focus.id).flatMap(machinePosition)
    case 'establishment':
      return fields.filter((field) => field.establishmentId === focus.id).flatMap((field) => fieldRings(field).flat())
    case 'fleet':
      return [...fields.flatMap((field) => fieldRings(field).flat()), ...machines.flatMap(machinePosition)]
  }
}
