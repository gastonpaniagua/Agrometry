"""Traslados por los bordes de los lotes, como si la máquina siguiera los alambrados."""

import heapq
import math
from collections import defaultdict
from itertools import combinations, count, pairwise

from agrosim import geo
from agrosim.geo import Point

MAX_ROAD_WIDTH_M = 30  # Entre lotes así de cercanos se puede cruzar en cualquier esquina.

Edge = tuple[Point, Point]


class BorderPaths:
    def __init__(self, rings: list[list[Point]]):
        """`rings` son los bordes exteriores de los lotes de un mismo establecimiento."""
        self._origin = rings[0][0]
        self._rings = [list(pairwise(geo.to_local(point, self._origin) for point in ring)) for ring in rings]
        self._crossings = [
            crossing for pair in combinations(range(len(rings)), 2) for crossing in self._find_crossings(*pair)]

    def route(self, start: Point, end: Point) -> list[Point]:
        """Puntos desde el borde más cercano a `start` hasta `end`, incluido."""
        entry, entry_edge = self._nearest_border(geo.to_local(start, self._origin))
        leave, leave_edge = self._nearest_border(geo.to_local(end, self._origin))
        path = self._shortest_path(entry, leave, [(entry, entry_edge), (leave, leave_edge)])
        return [*(geo.to_geographic(point, self._origin) for point in path), end]

    def farthest_corner(self, start: Point) -> Point:
        origin = geo.to_local(start, self._origin)
        corners = (corner for ring in self._rings for corner, _ in ring)
        return geo.to_geographic(max(corners, key=lambda corner: math.dist(origin, corner)), self._origin)

    def _nearest_border(self, point: Point) -> tuple[Point, Edge]:
        candidates = ((_project(point, edge), edge) for ring in self._rings for edge in ring)
        return min(candidates, key=lambda candidate: math.dist(point, candidate[0]))

    def _find_crossings(self, first: int, second: int) -> list[tuple[Point, Point, Edge]]:
        """Pasos de una esquina de un lote al borde del otro: el más corto y todos los que cruzan un camino."""
        candidates = [
            (corner, _project(corner, edge), edge)
            for corners, borders in ((first, second), (second, first))
            for corner, _ in self._rings[corners]
            for edge in self._rings[borders]]
        others = [edge for index, ring in enumerate(self._rings) if index not in (first, second) for edge in ring]
        # Si hay otro lote en el medio, se llega rodeándolo y no a través de él.
        candidates = [
            candidate for candidate in candidates
            if not any(_intersect(candidate[:2], edge) for edge in others)]
        if not candidates:
            return []
        shortest = min(candidates, key=_crossing_length)
        return [
            candidate for candidate in candidates
            if candidate is shortest or _crossing_length(candidate) <= MAX_ROAD_WIDTH_M]

    def _shortest_path(self, start: Point, end: Point, stops: list[tuple[Point, Edge]]) -> list[Point]:
        """Algoritmo de Dijkstra sobre los bordes y los pasos entre lotes."""
        neighbors = self._connect(stops)
        order = count()
        pending = [(0.0, next(order), start, None)]
        previous = {}
        while pending:
            traveled, _, point, origin = heapq.heappop(pending)
            if point in previous:
                continue
            previous[point] = origin
            if point == end:
                break
            for neighbor in neighbors[point]:
                if neighbor not in previous:
                    heapq.heappush(pending, (traveled + math.dist(point, neighbor), next(order), neighbor, point))

        if end not in previous:
            return [start, end]
        path = [end]
        while previous[path[-1]] is not None:
            path.append(previous[path[-1]])
        return path[::-1]

    def _connect(self, stops: list[tuple[Point, Edge]]) -> dict[Point, set[Point]]:
        points_on = defaultdict(set)
        for point, edge in [*stops, *((landing, edge) for _, landing, edge in self._crossings)]:
            points_on[edge].add(point)

        links = [(corner, landing) for corner, landing, _ in self._crossings]
        for ring in self._rings:
            for edge in ring:
                points = sorted({*edge, *points_on[edge]}, key=lambda point: math.dist(edge[0], point))
                links += pairwise(points)

        neighbors = defaultdict(set)
        for a, b in links:
            neighbors[a].add(b)
            neighbors[b].add(a)
        return neighbors


def _crossing_length(crossing: tuple[Point, Point, Edge]) -> float:
    return math.dist(crossing[0], crossing[1])


def _project(point: Point, edge: Edge) -> Point:
    """Punto del lado más cercano al dado."""
    (ax, ay), (bx, by) = edge
    length_squared = (bx - ax) ** 2 + (by - ay) ** 2
    ratio = ((point[0] - ax) * (bx - ax) + (point[1] - ay) * (by - ay)) / length_squared if length_squared else 0
    # Devuelve la esquina exacta para que el grafo la reconozca como el mismo punto.
    if ratio <= 0:
        return edge[0]
    if ratio >= 1:
        return edge[1]
    return ax + ratio * (bx - ax), ay + ratio * (by - ay)


def _intersect(first: Edge, second: Edge) -> bool:
    def side(edge: Edge, point: Point) -> float:
        (ax, ay), (bx, by) = edge
        return (bx - ax) * (point[1] - ay) - (by - ay) * (point[0] - ax)

    return (
        side(first, second[0]) * side(first, second[1]) < 0
        and side(second, first[0]) * side(second, first[1]) < 0)
