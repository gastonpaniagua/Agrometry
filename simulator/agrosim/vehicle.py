"""Comportamiento físico de una máquina: por dónde anda y qué miden sus sensores."""

import random
from collections import deque
from enum import Enum

from agrosim import geo
from agrosim.routes import BorderPaths

AMBIENT_TEMPERATURE_C = 25
DEFAULT_WORKING_WIDTH_M = 10
LITERS_PER_HP_TANK = 2
LITERS_PER_HP_HOUR = 0.19  # Consumo típico de un motor diésel por cada HP entregado.
WORK_SPEED_KMH = {"HARVESTER": 5.5, "SPRAYER": 16}
TRANSPORT_SPEED_KMH = {"HARVESTER": 22}


class Activity(Enum):
    STOPPED = "detenida"
    IDLE = "ralentí"
    WORK = "trabajando"
    TRANSPORT = "en transporte"


RPM = {Activity.IDLE: 850, Activity.WORK: 1950, Activity.TRANSPORT: 1700}
LOAD_PCT = {Activity.STOPPED: 0, Activity.IDLE: 10, Activity.WORK: 75, Activity.TRANSPORT: 45}
TEMPERATURE_C = {
    Activity.STOPPED: AMBIENT_TEMPERATURE_C, Activity.IDLE: 76, Activity.WORK: 88, Activity.TRANSPORT: 84}


class Vehicle:
    def __init__(self, machine: dict, fields: list[dict], last_measurement: dict, has_implement_sensor: bool):
        """`fields` son los lotes de un mismo establecimiento; el primero es donde empieza."""
        self.code = machine["code"]
        self._type = machine["type"]
        self._power_hp = machine["powerHp"] or 150
        self._width = machine["workingWidthM"] or DEFAULT_WORKING_WIDTH_M
        self._fields = deque(fields)
        self._paths = BorderPaths([_ring(field) for field in fields])
        self._has_implement_sensor = has_implement_sensor

        # Retoma lo último informado para que horas y combustible no salten al reiniciar el simulador.
        self._engine_hours = max(machine["engineHours"], last_measurement.get("engineHours") or 0)
        self._fuel_pct = last_measurement.get("fuelLevelPct") or random.uniform(60, 95)
        self._temperature = float(AMBIENT_TEMPERATURE_C)

        self.overheating = False
        self.fuel_drain = False
        self._pauses: deque[tuple[Activity, float]] = deque()
        self._route: deque[tuple[geo.Point, Activity]] = deque()
        self._heading = 0.0
        self._position: geo.Point | None = None
        self._plan_work()
        self._position = self._route.popleft()[0]
        self.activity = Activity.STOPPED
        self._pauses.extend([(Activity.STOPPED, 10), (Activity.IDLE, 15)])
        self._until_next_idle = 240.0

    def drive_to_next_field(self) -> None:
        self._fields.rotate(-1)
        self._route.clear()
        if len(self._fields) == 1:
            # Con un solo lote lo bordea hasta la otra punta y vuelve.
            self._travel_to(self._paths.farthest_corner(self._position))
        self._plan_work()

    def refuel(self) -> None:
        self._pauses.append((Activity.STOPPED, 30))
        self._fuel_pct = 95.0

    def step(self, seconds: float) -> dict:
        """Avanza la simulación y devuelve las mediciones, sin fecha ni número de secuencia."""
        if self._pauses:
            self._pause(seconds)
        else:
            self._move(seconds)
        self._update_engine(seconds)
        return self._reading()

    def _plan_work(self) -> None:
        blocks = geo.swaths(_ring(self._fields[0]), self._width)
        if not blocks:
            raise SystemExit(f"El lote {self._fields[0]['name']} es muy chico para el ancho de {self.code}")
        rows = [(index == 0, row) for block in blocks for index, row in enumerate(block)]
        # Empieza en una pasada cualquiera para no arrancar siempre desde la misma esquina.
        first = random.randrange(len(rows))
        for index, (opens_block, (start, end)) in enumerate(rows[first:] + rows[:first]):
            # El giro en la cabecera cuenta como trabajo; al lote y a cada bloque de pasadas se llega en transporte.
            if index == 0 or opens_block:
                self._travel_to(start)
            else:
                self._route.append((start, Activity.WORK))
            self._route.append((end, Activity.WORK))

    def _travel_to(self, target: geo.Point) -> None:
        origin = self._route[-1][0] if self._route else self._position
        points = [target] if origin is None else self._paths.route(origin, target)
        self._route.extend((point, Activity.TRANSPORT) for point in points)

    def _pause(self, seconds: float) -> None:
        self.activity, remaining = self._pauses.popleft()
        if remaining > seconds:
            self._pauses.appendleft((self.activity, remaining - seconds))

    def _move(self, elapsed: float) -> None:
        seconds = elapsed
        while seconds > 0:
            if not self._route:
                self._plan_work()
            target, self.activity = self._route[0]
            meters_per_second = self._speed_kmh() / 3.6
            remaining = geo.distance(self._position, target)
            if remaining > 0:
                self._heading = geo.heading(self._position, target)
            if remaining > meters_per_second * seconds:
                self._position = geo.advance(self._position, target, meters_per_second * seconds)
                break
            self._position = target
            self._route.popleft()
            seconds -= remaining / meters_per_second

        if self.activity is Activity.WORK:
            self._until_next_idle -= elapsed
            if self._until_next_idle <= 0:
                self._pauses.append((Activity.IDLE, 45))
                self._until_next_idle = 240.0

    def _speed_kmh(self) -> float:
        if self.activity is Activity.WORK:
            return WORK_SPEED_KMH.get(self._type, 8)
        if self.activity is Activity.TRANSPORT:
            return TRANSPORT_SPEED_KMH.get(self._type, 28)
        return 0

    def _fuel_rate(self) -> float:
        return self._power_hp * LOAD_PCT[self.activity] / 100 * LITERS_PER_HP_HOUR

    def _update_engine(self, seconds: float) -> None:
        running = self.activity is not Activity.STOPPED
        hours = seconds / 3600
        if running:
            self._engine_hours += hours
        consumed_pct = self._fuel_rate() * hours / (self._power_hp * LITERS_PER_HP_TANK) * 100
        self._fuel_pct = max(1.0, self._fuel_pct - consumed_pct)
        if self.fuel_drain and running and self._fuel_pct > 6:
            # Comprime horas de consumo en minutos para que la demo llegue al nivel bajo.
            self._fuel_pct = max(6.0, self._fuel_pct - 0.8 * seconds)

        target = 113 if self.overheating and running else TEMPERATURE_C[self.activity]
        self._temperature += (target - self._temperature) * min(1.0, seconds / 60)

    def _reading(self) -> dict:
        running = self.activity is not Activity.STOPPED
        speed = self._speed_kmh()
        longitude, latitude = self._position
        reading = {
            "latitude": round(latitude, 7),
            "longitude": round(longitude, 7),
            "gpsAccuracyM": round(random.uniform(0.8, 2.5), 1),
            "speedKmh": round(_noise(speed, 0.05), 1),
            "headingDeg": round(self._heading, 1),
            "engineRpm": round(_noise(RPM.get(self.activity, 0), 0.02)),
            "engineTemperatureC": round(self._temperature, 1),
            "engineLoadPct": round(_noise(LOAD_PCT[self.activity], 0.08), 1),
            "engineHours": round(self._engine_hours, 3),
            "oilPressureBar": round(_noise(4.0, 0.05), 1) if running else 0,
            "batteryVoltage": round(_noise(13.9 if running else 12.6, 0.01), 1),
            "fuelRateLph": round(_noise(self._fuel_rate(), 0.05), 1),
            "fuelLevelPct": round(self._fuel_pct, 1),
        }
        if self._has_implement_sensor:
            reading["implementActive"] = self.activity is Activity.WORK
        return reading


def _ring(field: dict) -> list[geo.Point]:
    return [tuple(point) for point in field["boundary"]["coordinates"][0]]


def _noise(value: float, ratio: float) -> float:
    return value * random.uniform(1 - ratio, 1 + ratio)
