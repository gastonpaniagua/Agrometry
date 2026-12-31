import type { TrackPoint } from '@/api/types'

/**
 * Divide el recorrido en líneas de un solo estado. Cada una llega hasta el primer punto de la
 * siguiente para no dejar huecos en los cambios de estado, pero nunca cruza un corte de datos.
 */
export function trackLines(track: TrackPoint[]): TrackPoint[][] {
  const lines: TrackPoint[][] = []
  let line: TrackPoint[] = []
  for (const point of track) {
    const previous = line.at(-1)
    if (previous && previous.segment !== point.segment) {
      lines.push(line)
      line = []
    } else if (previous && line[0].operationalStatus !== point.operationalStatus) {
      lines.push([...line, point])
      line = []
    }
    line.push(point)
  }
  if (line.length > 0) {
    lines.push(line)
  }
  return lines
}
