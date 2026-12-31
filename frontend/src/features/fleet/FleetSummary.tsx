import type { FleetOverview } from '@/api/types'
import { STATUS_INFO, STATUSES } from './status'

export function FleetSummary({ overview }: { overview: FleetOverview }) {
  const { totalMachines, byOperationalStatus, byConnectivity, neverConnected } = overview
  return (
    <ul aria-label="Resumen de la flota" className="flex flex-wrap items-baseline gap-x-5 gap-y-1 text-[15px]">
      <li className="text-[17px] font-bold">
        {totalMachines} {totalMachines === 1 ? 'máquina' : 'máquinas'}
      </li>
      {STATUSES.filter((status) => byOperationalStatus[status] > 0).map((status) => (
        <li key={status}>
          {byOperationalStatus[status]} {STATUS_INFO[status].label.toLowerCase()}
        </li>
      ))}
      {byConnectivity.SIN_COMUNICACION > 0 && (
        <li className="font-semibold text-destructive">{byConnectivity.SIN_COMUNICACION} sin comunicación</li>
      )}
      {neverConnected > 0 && <li>{neverConnected} sin conectar todavía</li>}
    </ul>
  )
}
