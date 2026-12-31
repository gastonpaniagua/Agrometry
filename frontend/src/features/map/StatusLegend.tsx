import { STATUS_INFO, STATUSES } from '@/features/fleet/status'

export function StatusLegend() {
  return (
    <ul
      aria-label="Referencias del mapa"
      className="absolute right-3 bottom-8 left-3 flex w-fit flex-wrap gap-x-4 gap-y-1 rounded-md bg-foreground px-3 py-2 text-[15px] text-white"
    >
      {STATUSES.map((status) => (
        <li key={status} className="flex items-center gap-1.5">
          <span
            className="size-3 rounded-full border-2 border-white"
            style={{ backgroundColor: STATUS_INFO[status].color }}
            aria-hidden="true"
          />
          {STATUS_INFO[status].label}
        </li>
      ))}
    </ul>
  )
}
