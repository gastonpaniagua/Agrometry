import type { MachineStatus, MachineType, OperationalStatus } from '@/api/types'
import { connectionOf, type Connection } from './status'

/** Una cadena vacía significa "todos". */
export interface MachineFilters {
  type: MachineType | ''
  status: OperationalStatus | ''
  connection: Connection | ''
}

export const NO_FILTERS: MachineFilters = { type: '', status: '', connection: '' }

export const filterMachines = (machines: MachineStatus[], filters: MachineFilters) =>
  machines.filter(
    (machine) =>
      (!filters.type || machine.machineType === filters.type) &&
      (!filters.status || machine.operationalStatus === filters.status) &&
      (!filters.connection || connectionOf(machine) === filters.connection),
  )
