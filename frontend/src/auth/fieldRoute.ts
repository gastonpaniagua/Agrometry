type Point = [x: number, y: number]

export interface FieldRoute {
  points: Point[]
  /** Distancia recorrida al llegar a cada punto. */
  distances: number[]
  passWidth: number
  minX: number
  maxX: number
}

const interpolate = (from: Point, to: Point, ratio: number): Point => [
  from[0] + (to[0] - from[0]) * ratio,
  from[1] + (to[1] - from[1]) * ratio,
]

const distance = (from: Point, to: Point) => Math.hypot(to[0] - from[0], to[1] - from[1])

/** Recorrido en zigzag que cubre un lote de cuatro lados, desde la esquina superior izquierda. */
export function fieldRoute(
  [topLeft, topRight, bottomRight, bottomLeft]: [Point, Point, Point, Point],
  passes: number,
): FieldRoute {
  const points: Point[] = []
  for (let pass = 0; pass < passes; pass++) {
    const ratio = (pass + 0.5) / passes
    const top = interpolate(topLeft, topRight, ratio)
    const bottom = interpolate(bottomLeft, bottomRight, ratio)
    const start = interpolate(top, bottom, pass === 0 ? 0 : 0.045)
    const end = interpolate(top, bottom, 0.955)
    points.push(...(pass % 2 === 0 ? [start, end] : [end, start]))
  }
  // La última pasada sale del lote.
  points[points.length - 1] = interpolate(topLeft, topRight, (passes - 0.5) / passes)

  const distances = [0]
  for (let i = 1; i < points.length; i++) {
    distances.push(distances[i - 1] + distance(points[i - 1], points[i]))
  }
  return {
    points,
    distances,
    passWidth: distance(topLeft, topRight) / passes,
    minX: bottomLeft[0],
    maxX: topRight[0],
  }
}

/** Posición de la máquina, lo que ya trabajó y su barral, según el avance entre 0 y 1. */
export function routeProgress({ points, distances, passWidth }: FieldRoute, progress: number) {
  const travelled = Math.max(0.5, progress * distances[distances.length - 1])
  let next = 1
  while (next < points.length - 1 && distances[next] < travelled) next++
  const from = points[next - 1]
  const to = points[next]
  const length = distance(from, to)
  const [x, y] = interpolate(from, to, (travelled - distances[next - 1]) / length)
  const boomX = ((from[1] - to[1]) / length) * (passWidth / 2)
  const boomY = ((to[0] - from[0]) / length) * (passWidth / 2)
  return {
    x,
    y,
    worked: `M${[...points.slice(0, next), [x, y]].map((point) => point.map((value) => value.toFixed(1)).join(' ')).join('L')}`,
    boom: `M${x - boomX} ${y - boomY}L${x + boomX} ${y + boomY}`,
  }
}
