import { WifiOff } from 'lucide-react'
import type { MachineStatus } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { CONNECTION_LABELS, connectionOf, statusInfo } from './status'

/** Sin señal se sigue mostrando el último estado: son dimensiones independientes. */
export function MachineBadges({ machine }: { machine: MachineStatus }) {
  const connection = connectionOf(machine)
  const { label, color } = statusInfo(machine.operationalStatus)

  return (
    <span className="flex flex-wrap gap-1">
      {connection !== 'NUNCA' && (
        <Badge className="text-white" style={{ backgroundColor: color }}>
          {connection === 'SIN_COMUNICACION' && machine.operationalStatus ? `Último estado: ${label}` : label}
        </Badge>
      )}
      {connection !== 'EN_LINEA' && (
        <Badge variant={connection === 'NUNCA' ? 'outline' : 'destructive'}>
          <WifiOff aria-hidden="true" />
          {CONNECTION_LABELS[connection]}
        </Badge>
      )}
    </span>
  )
}
