import type { AlertSeverity } from '@/api/types'

const BASE = 'grid size-5 place-items-center rounded-full border-2 text-xs leading-none font-bold'

/** Clases en lugar de un componente: Leaflet arma los marcadores con HTML, no con React. */
export const ALERT_BADGE_CLASSES: Record<AlertSeverity, string> = {
  CRITICA: `${BASE} border-white bg-red-600 text-white`,
  ADVERTENCIA: `${BASE} border-amber-900 bg-amber-300 text-amber-950`,
}
