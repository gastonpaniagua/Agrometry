import unittest
from itertools import groupby

from agrosim import geo
from agrosim.routes import BorderPaths
from agrosim.vehicle import Activity, Vehicle

ORIGIN = (-64.19, -33.08)


def point(east: float, north: float) -> geo.Point:
    return geo.to_geographic((east, north), ORIGIN)


def ring(*corners: tuple[float, float]) -> list[geo.Point]:
    return [point(*corner) for corner in (*corners, corners[0])]


def square(east: float, north: float = 0, size: float = 1000) -> list[geo.Point]:
    return ring((east, north), (east + size, north), (east + size, north + size), (east, north + size))


def meters(route: list[geo.Point]) -> list[tuple[int, int]]:
    """Posiciones redondeadas; donde dos lotes se tocan, el mismo punto puede aparecer dos veces seguidas."""
    return [stop for stop, _ in groupby((round(x), round(y)) for x, y in (geo.to_local(p, ORIGIN) for p in route))]


def length(route: list[geo.Point]) -> float:
    return sum(geo.distance(a, b) for a, b in zip(route, route[1:]))


# Lote en forma de U: el centro, abierto hacia el norte, quedó afuera.
U_SHAPE = ring((0, 0), (1500, 0), (1500, 1000), (1000, 1000), (1000, 300), (500, 300), (500, 1000), (0, 1000))


class BorderPathsTest(unittest.TestCase):
    def test_dentro_de_un_lote_va_por_el_borde_y_elige_el_lado_mas_corto(self):
        # Arrange
        paths = BorderPaths([square(0)])

        # Act
        route = paths.route(point(300, 10), point(990, 400))

        # Assert
        self.assertEqual([(300, 0), (1000, 0), (1000, 400), (990, 400)], meters(route))

    def test_cruza_al_lote_vecino_por_el_camino_que_los_separa(self):
        # Arrange
        paths = BorderPaths([square(0), square(1020)])

        # Act
        route = paths.route(point(500, 10), point(1500, 10))

        # Assert
        self.assertEqual([(500, 0), (1000, 0), (1020, 0), (1500, 0), (1500, 10)], meters(route))

    def test_rodea_el_lote_que_queda_en_el_medio(self):
        # Arrange
        paths = BorderPaths([square(0), square(1020), square(2040)])

        # Act
        route = paths.route(point(990, 400), point(2050, 400))

        # Assert
        self.assertFalse([stop for stop in meters(route) if 1020 < stop[0] < 2020 and 0 < stop[1] < 1000])
        self.assertGreater(length(route), 1020 + 2 * 400)

    def test_lotes_que_comparten_alambrado_quedan_conectados_sin_cruzar_el_campo(self):
        # Arrange: el segundo es más chico y sus esquinas caen en medio del lado del primero.
        paths = BorderPaths([square(0), square(1000, north=300, size=400)])

        # Act
        route = paths.route(point(500, 990), point(1390, 500))

        # Assert
        self.assertEqual(
            [(500, 1000), (1000, 1000), (1000, 700), (1400, 700), (1400, 500), (1390, 500)], meters(route))


class SwathsTest(unittest.TestCase):
    def test_un_lote_sin_recortes_se_trabaja_en_un_solo_bloque_de_ida_y_vuelta(self):
        # Act
        blocks = geo.swaths(square(0), 10)

        # Assert
        self.assertEqual(1, len(blocks))
        self.assertEqual(100, len(blocks[0]))
        for (_, end), (start, _) in zip(blocks[0], blocks[0][1:]):
            self.assertAlmostEqual(10, geo.distance(end, start), places=1)

    def test_una_zona_excluida_separa_las_pasadas_y_no_se_cruza(self):
        # Act
        blocks = geo.swaths(U_SHAPE, 10)

        # Assert
        self.assertEqual(3, len(blocks))
        self.assertEqual(30 + 70 + 70, sum(len(block) for block in blocks))
        for block in blocks:
            for (_, end), (start, _) in zip(block, block[1:]):
                self.assertLess(geo.distance(end, start), 15)


class VehicleTest(unittest.TestCase):
    def test_con_un_solo_lote_el_traslado_lo_bordea_sin_salir_al_campo(self):
        # Arrange
        vehicle = self.vehicle(square(0))

        # Act
        vehicle.drive_to_next_field()
        positions = self.transport_positions(vehicle)

        # Assert
        self.assertGreater(length(positions), 1000)
        for east, north in meters(positions):
            self.assertTrue(-1 <= east <= 1001 and -1 <= north <= 1001, (east, north))

    def test_la_zona_excluida_no_se_atraviesa_en_toda_la_jornada(self):
        # Arrange
        vehicle = self.vehicle(U_SHAPE)

        # Act
        readings = [vehicle.step(5) for _ in range(20_000)]

        # Assert
        visited = meters([(reading["longitude"], reading["latitude"]) for reading in readings])
        self.assertTrue(any(east < 400 and north > 500 for east, north in visited))
        self.assertTrue(any(east > 1100 and north > 500 for east, north in visited))
        self.assertFalse([stop for stop in visited if 505 < stop[0] < 995 and stop[1] > 305])

    @staticmethod
    def vehicle(*rings: list[geo.Point]) -> Vehicle:
        machine = {"code": "TRACTOR-001", "type": "TRACTOR", "powerHp": 150, "workingWidthM": 20, "engineHours": 0}
        fields = [
            {"name": f"Lote {index}", "boundary": {"coordinates": [border]}} for index, border in enumerate(rings)]
        return Vehicle(machine, fields, {}, has_implement_sensor=True)

    @staticmethod
    def transport_positions(vehicle: Vehicle) -> list[geo.Point]:
        positions = []
        while not positions or vehicle.activity is Activity.TRANSPORT:
            reading = vehicle.step(1)
            if vehicle.activity is Activity.TRANSPORT:
                positions.append((reading["longitude"], reading["latitude"]))
        return positions


if __name__ == "__main__":
    unittest.main()
