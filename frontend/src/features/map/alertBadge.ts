import type { AlertSeverity } from '@/api/types'

const BASE = 'grid size-4 place-items-center rounded-full border text-[0.625rem] leading-none font-bold'

/** Clases en lugar de un componente: Leaflet arma los marcadores con HTML, no con React. */
export const ALERT_BADGE_CLASSES: Record<AlertSeverity, string> = {
  CRITICA: `${BASE} border-white bg-red-600 text-white`,
  ADVERTENCIA: `${BASE} border-amber-900 bg-amber-300 text-amber-950`,
}
