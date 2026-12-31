import { STATUS_INFO, STATUSES } from '@/features/fleet/status'

export function StatusLegend({ children }: { children?: React.ReactNode }) {
  return (
    <ul aria-label="Referencias del mapa" className="flex flex-wrap gap-x-4 gap-y-1 border-t px-3 py-2 text-xs">
      {STATUSES.map((status) => (
        <li key={status} className="flex items-center gap-1.5">
          <span
            className="grid size-4 place-items-center rounded-full text-[0.625rem] font-bold text-white"
            style={{ backgroundColor: STATUS_INFO[status].color }}
            aria-hidden="true"
          >
            {STATUS_INFO[status].letter}
          </span>
          {STATUS_INFO[status].label}
        </li>
      ))}
      {children}
    </ul>
  )
}
