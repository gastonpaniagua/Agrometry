"""Configuración desde variables de entorno o el .env de la raíz del repositorio."""

import os
from dataclasses import dataclass, field
from pathlib import Path

ENV_FILE = Path(__file__).resolve().parents[2] / ".env"


@dataclass(frozen=True)
class Config:
    api_url: str
    email: str
    password: str = field(repr=False)
    mqtt_host: str
    mqtt_port: int
    mqtt_password: str = field(repr=False)


def _read_env_file(path: Path) -> dict[str, str]:
    if not path.exists():
        return {}
    values = {}
    for line in path.read_text(encoding="utf-8-sig").splitlines():
        key, separator, value = line.strip().partition("=")
        if separator and not key.startswith("#"):
            values[key.strip()] = value.strip()
    return values


def load_config() -> Config:
    # Las variables de entorno tienen prioridad sobre el archivo, igual que en el backend.
    values = {**_read_env_file(ENV_FILE), **os.environ}

    def required(name: str) -> str:
        if not values.get(name):
            raise SystemExit(f"Falta definir {name} en el archivo .env")
        return values[name]

    return Config(
        api_url=values.get("SIMULATOR_API_URL", "http://localhost:8080").rstrip("/"),
        email=values.get("SIMULATOR_EMAIL", "demo@agrometry.local"),
        password=values.get("SIMULATOR_PASSWORD") or required("DEMO_ADMIN_PASSWORD"),
        mqtt_host=values.get("MQTT_HOST", "localhost"),
        mqtt_port=int(values.get("MQTT_PORT", "1883")),
        mqtt_password=required("MQTT_SIMULATOR_PASSWORD"),
    )
