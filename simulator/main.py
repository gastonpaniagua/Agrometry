"""Simulador de telemetría de Agrometry: publica por MQTT datos de las máquinas cargadas en la API."""

import argparse
import json
import sys
import threading
import time
from datetime import datetime, timezone

import paho.mqtt.client as mqtt

from agrosim.api import ApiClient
from agrosim.config import Config, load_config
from agrosim.scenarios import DESCRIPTIONS, Scenario, scenario_at
from agrosim.vehicle import Vehicle

CONNECTION_TIMEOUT_SECONDS = 10


class Publisher:
    """Cuenta las confirmaciones del broker para no cerrar con mensajes en camino."""

    def __init__(self, client: mqtt.Client):
        self._client = client
        self._sent = 0
        self._confirmed = 0
        client.on_publish = self._on_publish

    def publish(self, topic: str, message: dict) -> None:
        self._sent += 1
        self._client.publish(topic, json.dumps(message), qos=1)

    def wait_for_confirmations(self) -> None:
        deadline = time.monotonic() + CONNECTION_TIMEOUT_SECONDS
        while self._confirmed < self._sent and time.monotonic() < deadline:
            time.sleep(0.1)
        print(f"Mensajes enviados: {self._sent}, confirmados por el broker: {self._confirmed}")

    def _on_publish(self, client, userdata, message_id, reason_code, properties):
        self._confirmed += 1


class SimulatedMachine:
    def __init__(self, index: int, vehicle: Vehicle, topic: str, publisher: Publisher, arguments):
        self._index = index
        self._vehicle = vehicle
        self._topic = topic
        self._publisher = publisher
        self._arguments = arguments
        self._scenario: Scenario | None = None
        self._scenario_started = 0.0
        # Sigue creciendo entre ejecuciones sin guardar nada en disco.
        self._sequence = int(time.time())

    def tick(self, seconds: float, elapsed: float) -> None:
        name = self._arguments.escenario or scenario_at(self._index, elapsed, self._arguments.rotacion)
        if self._scenario is None or self._scenario.name != name:
            self.close()
            self._scenario = Scenario(name, self._vehicle, self._send, self._arguments.corte)
            self._scenario_started = elapsed
            print(f"{self._vehicle.code}: {DESCRIPTIONS[name]}")

        self._sequence += 1
        message = {
            "sequenceNumber": self._sequence,
            "measuredAt": datetime.now(timezone.utc).isoformat(timespec="milliseconds"),
            **self._vehicle.step(seconds)}
        self._scenario.deliver(message, elapsed - self._scenario_started)

    def close(self) -> None:
        if self._scenario:
            self._scenario.close()

    def _send(self, message: dict) -> None:
        self._publisher.publish(self._topic, message)


def positive(value: str) -> float:
    number = float(value)
    if number <= 0:
        raise argparse.ArgumentTypeError("debe ser mayor que cero")
    return number


def parse_arguments():
    parser = argparse.ArgumentParser(
        description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="escenarios:\n" + "\n".join(f"  {name:<12} {text}" for name, text in DESCRIPTIONS.items()))
    parser.add_argument("--escenario", choices=DESCRIPTIONS, help="usa uno solo; si se omite, van rotando")
    parser.add_argument("--intervalo", type=positive, default=5, help="segundos entre mensajes (5)")
    parser.add_argument("--rotacion", type=positive, default=300, help="segundos por escenario (300)")
    parser.add_argument("--corte", type=positive, default=180, help="segundos sin señal del escenario corte (180)")
    parser.add_argument("--duracion", type=positive, help="segundos hasta terminar; si se omite, sigue hasta Ctrl+C")
    return parser.parse_args()


def connect(config: Config) -> mqtt.Client:
    connected = threading.Event()
    failure = []

    def on_connect(client, userdata, flags, reason_code, properties):
        if reason_code.is_failure:
            failure.append(str(reason_code))
        connected.set()

    client = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2)
    client.username_pw_set("agrometry-simulator", config.mqtt_password)
    client.max_queued_messages_set(0)
    client.on_connect = on_connect
    try:
        client.connect(config.mqtt_host, config.mqtt_port)
    except OSError as error:
        raise SystemExit(f"No se pudo conectar con el broker MQTT: {error}") from error
    client.loop_start()
    if not connected.wait(CONNECTION_TIMEOUT_SECONDS) or failure:
        client.loop_stop()
        raise SystemExit(f"El broker MQTT rechazó la conexión: {failure[0] if failure else 'sin respuesta'}")
    return client


def build_machines(api: ApiClient, publisher: Publisher, arguments) -> list[SimulatedMachine]:
    organization_id = api.organization_id()
    fields = api.fields()
    machines = [machine for machine in api.machines() if machine["currentDevice"]]
    if not machines or not fields:
        raise SystemExit("Hace falta al menos un lote y una máquina con dispositivo instalado")

    simulated = []
    for index, machine in enumerate(machines):
        home = fields[index % len(fields)]
        nearby = [
            field for field in fields
            if field["establishmentId"] == home["establishmentId"] and field["id"] != home["id"]]
        # Una de cada tres no tiene sensor de implemento, así el backend resuelve su estado con PostGIS.
        vehicle = Vehicle(
            machine, [home, *nearby], api.last_measurement(machine["id"]), has_implement_sensor=index % 3 != 2)
        topic = f"org/{organization_id}/devices/{machine['currentDevice']['serialNumber']}/telemetry"
        simulated.append(SimulatedMachine(index, vehicle, topic, publisher, arguments))
    return simulated


def run(machines: list[SimulatedMachine], interval: float, duration: float | None) -> None:
    started = previous = time.monotonic()
    while duration is None or previous - started < duration:
        time.sleep(interval)
        now = time.monotonic()
        for machine in machines:
            machine.tick(now - previous, now - started)
        previous = now


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8", line_buffering=True)
    arguments = parse_arguments()
    config = load_config()
    api = ApiClient(config.api_url)
    api.login(config.email, config.password)
    client = connect(config)
    publisher = Publisher(client)
    machines = build_machines(api, publisher, arguments)
    print(f"Simulando {len(machines)} máquinas. Ctrl+C para terminar.")
    try:
        run(machines, arguments.intervalo, arguments.duracion)
    except KeyboardInterrupt:
        print("Terminando...")
    finally:
        for machine in machines:
            machine.close()
        publisher.wait_for_confirmations()
        client.disconnect()
        client.loop_stop()


if __name__ == "__main__":
    main()
