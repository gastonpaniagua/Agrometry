import type { MachineStatus } from '@/api/types'
import { statusInfo } from './status'

/** Punteado cuando no hay comunicación, igual que en el mapa. */
export function StatusDot({ machine }: { machine: MachineStatus }) {
  const { color } = statusInfo(machine.operationalStatus)
  const online = machine.connectivity === 'EN_LINEA'
  return (
    <span
      aria-hidden="true"
      className={`size-3 shrink-0 rounded-full border-2 ${online ? '' : 'border-dashed bg-white'}`}
      style={{ borderColor: color, backgroundColor: online ? color : undefined }}
    />
  )
}
