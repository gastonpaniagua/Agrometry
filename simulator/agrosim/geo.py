"""Geometría sobre un plano local en metros, suficiente para distancias de pocos kilómetros."""

import math

METERS_PER_DEGREE = 111_320

Point = tuple[float, float]  # (longitud, latitud), igual que GeoJSON


def to_local(point: Point, origin: Point) -> Point:
    return (
        (point[0] - origin[0]) * METERS_PER_DEGREE * math.cos(math.radians(origin[1])),
        (point[1] - origin[1]) * METERS_PER_DEGREE)


def to_geographic(point: Point, origin: Point) -> Point:
    return (
        origin[0] + point[0] / (METERS_PER_DEGREE * math.cos(math.radians(origin[1]))),
        origin[1] + point[1] / METERS_PER_DEGREE)


def distance(start: Point, end: Point) -> float:
    return math.hypot(*to_local(end, start))


def heading(start: Point, end: Point) -> float:
    east, north = to_local(end, start)
    return math.degrees(math.atan2(east, north)) % 360


def advance(start: Point, end: Point, meters: float) -> Point:
    east, north = to_local(end, start)
    ratio = meters / math.hypot(east, north)
    return to_geographic((east * ratio, north * ratio), start)


def swaths(ring: list[Point], width: float) -> list[tuple[Point, Point]]:
    """Pasadas paralelas al lado más largo del lote, en ida y vuelta y separadas por el ancho de labor."""
    origin = ring[0]
    local = [to_local(point, origin) for point in ring]
    edges = list(zip(local, local[1:]))
    (x1, y1), (x2, y2) = max(edges, key=lambda edge: math.dist(*edge))
    angle = math.atan2(y2 - y1, x2 - x1)

    # Con el lado más largo en horizontal, cada pasada es un corte a "y" constante.
    rotated = [(_rotate(a, -angle), _rotate(b, -angle)) for a, b in edges]
    lowest = min(y for edge in rotated for _, y in edge)
    highest = max(y for edge in rotated for _, y in edge)

    result = []
    y = lowest + width / 2
    while y < highest:
        crossings = sorted(
            ax + (y - ay) * (bx - ax) / (by - ay)
            for (ax, ay), (bx, by) in rotated if (ay > y) != (by > y))
        row = [
            (left + width / 2, right - width / 2)
            for left, right in zip(crossings[::2], crossings[1::2]) if right - left > 2 * width]
        if len(result) % 2:
            row = [(right, left) for left, right in reversed(row)]
        result += [
            tuple(to_geographic(_rotate((x, y), angle), origin) for x in segment) for segment in row]
        y += width
    return result


def _rotate(point: Point, angle: float) -> Point:
    x, y = point
    return x * math.cos(angle) - y * math.sin(angle), x * math.sin(angle) + y * math.cos(angle)
