import type { Field } from '@/api/types'

type Point = [x: number, y: number]

export interface FieldShape {
  /** Trazado SVG del límite, con sus huecos. */
  path: string
  /** Trazado SVG de la parte hecha, desde el oeste. */
  donePath: string
  viewBox: string
}

const SIZE = 100
const MARGIN = 12

/**
 * Silueta del lote con una parte pintada igual al avance. Muestra cuánto se hizo y no por dónde: la API informa
 * las hectáreas, no la figura recorrida.
 */
export function fieldShape({ boundary }: Field, progressPct: number): FieldShape {
  const rings = project(boundary.coordinates)
  const done = progressPct >= 100 ? rings : westernPart(rings, Math.max(progressPct, 0) / 100)
  const xs = rings[0].map(([x]) => x)
  const ys = rings[0].map(([, y]) => y)
  const [left, top] = [Math.min(...xs), Math.min(...ys)]
  const box = [left, top, Math.max(...xs) - left, Math.max(...ys) - top]
  return {
    path: toPath(rings),
    donePath: toPath(done),
    viewBox: [box[0] - MARGIN, box[1] - MARGIN, box[2] + 2 * MARGIN, box[3] + 2 * MARGIN].join(' '),
  }
}

/** A un plano donde el lado mayor mide SIZE, con el norte hacia arriba. */
function project(coordinates: [number, number][][]): Point[][] {
  const [originX, originY] = coordinates[0][0]
  const narrowing = Math.cos((originY * Math.PI) / 180)
  const local = coordinates.map((ring) =>
    ring.map(([longitude, latitude]): Point => [(longitude - originX) * narrowing, originY - latitude]),
  )
  const extent = (axis: 0 | 1) => {
    const values = local[0].map((point) => point[axis])
    return Math.max(...values) - Math.min(...values)
  }
  const scale = SIZE / Math.max(extent(0), extent(1))
  return local.map((ring) => ring.map(([x, y]): Point => [x * scale, y * scale]))
}

/** Busca por bisección el corte que deja a la izquierda la fracción pedida de la superficie. */
function westernPart(rings: Point[][], fraction: number): Point[][] {
  if (fraction === 0) return []
  const xs = rings[0].map(([x]) => x)
  const target = area(rings) * fraction
  let low = Math.min(...xs)
  let high = Math.max(...xs)
  for (let step = 0; step < 30; step++) {
    const middle = (low + high) / 2
    if (area(clip(rings, middle)) < target) low = middle
    else high = middle
  }
  return clip(rings, high)
}

const clip = (rings: Point[][], limit: number) => rings.map((ring) => clipRing(ring, limit))

/** Sutherland-Hodgman contra una sola recta vertical. */
function clipRing(ring: Point[], limit: number): Point[] {
  const result: Point[] = []
  for (let i = 1; i < ring.length; i++) {
    const [start, end] = [ring[i - 1], ring[i]]
    if (start[0] <= limit) result.push(start)
    if (start[0] <= limit !== end[0] <= limit) {
      const ratio = (limit - start[0]) / (end[0] - start[0])
      result.push([limit, start[1] + ratio * (end[1] - start[1])])
    }
  }
  return result.length > 0 ? [...result, result[0]] : []
}

/** El primer anillo es el borde; los demás son huecos. */
const area = ([outer, ...holes]: Point[][]) => holes.reduce((total, hole) => total - ringArea(hole), ringArea(outer))

function ringArea(ring: Point[]): number {
  let doubled = 0
  for (let i = 1; i < ring.length; i++) {
    doubled += ring[i - 1][0] * ring[i][1] - ring[i][0] * ring[i - 1][1]
  }
  return Math.abs(doubled) / 2
}

const toPath = (rings: Point[][]) =>
  rings
    .filter((ring) => ring.length > 0)
    .map((ring) => `M${ring.map(([x, y]) => `${x.toFixed(2)} ${y.toFixed(2)}`).join('L')}Z`)
    .join('')
