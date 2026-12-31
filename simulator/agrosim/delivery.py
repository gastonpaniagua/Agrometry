"""Cómo llegan los mensajes: la medición siempre es correcta, lo que falla es la red."""

import random
from collections.abc import Callable

Send = Callable[[dict], None]

SHUFFLED_BATCH = 5


class Direct:
    def __init__(self, send: Send):
        self._send = send

    def deliver(self, message: dict, elapsed: float) -> None:
        self._send(message)

    def close(self) -> None:
        """Entrega lo que haya quedado pendiente."""


class Duplicated(Direct):
    def deliver(self, message: dict, elapsed: float) -> None:
        self._send(message)
        self._send(message)


class Shuffled(Direct):
    def __init__(self, send: Send):
        super().__init__(send)
        self._batch: list[dict] = []

    def deliver(self, message: dict, elapsed: float) -> None:
        self._batch.append(message)
        if len(self._batch) == SHUFFLED_BATCH:
            self.close()

    def close(self) -> None:
        random.shuffle(self._batch)
        for message in self._batch:
            self._send(message)
        self._batch.clear()


class Outage(Direct):
    """Alterna un corte con un período en línea de un minuto."""

    ONLINE_SECONDS = 60

    def __init__(self, send: Send, outage_seconds: float):
        super().__init__(send)
        self._outage_seconds = outage_seconds
        self._pending: list[dict] = []

    def deliver(self, message: dict, elapsed: float) -> None:
        if elapsed % (self._outage_seconds + self.ONLINE_SECONDS) < self._outage_seconds:
            self._pending.append(message)
            return
        # Al volver la señal manda primero el dato actual y después los atrasados.
        self._send(message)
        self.close()

    def close(self) -> None:
        if self._pending:
            print(f"  Vuelve la señal: se envían {len(self._pending)} mensajes atrasados")
        for message in self._pending:
            self._send(message)
        self._pending.clear()
