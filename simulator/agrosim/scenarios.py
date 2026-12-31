"""Escenarios de la demo. Cada uno modifica la máquina o la entrega de sus mensajes."""

from agrosim.delivery import Direct, Duplicated, Outage, Send, Shuffled
from agrosim.vehicle import Vehicle

DESCRIPTIONS = {
    "trabajo": "trabajo normal en el lote",
    "transporte": "traslado a otro lote del establecimiento",
    "corte": "corte de señal con reenvío atrasado",
    "duplicados": "cada mensaje se envía dos veces",
    "desorden": "los mensajes llegan desordenados",
    "temperatura": "temperatura de motor alta",
    "combustible": "combustible bajo",
}

# Tres máquinas consecutivas arrancan en trabajo, corte y temperatura.
ROTATION = ["trabajo", "transporte", "corte", "duplicados", "temperatura", "desorden", "combustible"]
ROTATION_STEP = 2


class Scenario:
    def __init__(self, name: str, vehicle: Vehicle, send: Send, outage_seconds: float):
        self.name = name
        self._vehicle = vehicle
        self._delivery = {
            "corte": lambda: Outage(send, outage_seconds),
            "duplicados": lambda: Duplicated(send),
            "desorden": lambda: Shuffled(send),
        }.get(name, lambda: Direct(send))()

        vehicle.overheating = name == "temperatura"
        vehicle.fuel_drain = name == "combustible"
        if name == "transporte":
            vehicle.drive_to_next_field()

    def deliver(self, message: dict, elapsed: float) -> None:
        self._delivery.deliver(message, elapsed)

    def close(self) -> None:
        self._delivery.close()
        self._vehicle.overheating = False
        self._vehicle.fuel_drain = False
        if self.name == "combustible":
            self._vehicle.refuel()


def scenario_at(machine_index: int, elapsed: float, rotation_seconds: float) -> str:
    return ROTATION[(machine_index * ROTATION_STEP + int(elapsed // rotation_seconds)) % len(ROTATION)]
