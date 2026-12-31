"""Cliente mínimo de la API de Agrometry."""

import json
import urllib.error
import urllib.request


class ApiClient:
    def __init__(self, base_url: str):
        self._base_url = base_url
        self._token = None

    def login(self, email: str, password: str) -> None:
        self._token = self._request("/api/auth/login", {"email": email, "password": password})["accessToken"]

    def organization_id(self) -> str:
        return self._request("/api/auth/me")["organizationId"]

    def machines(self) -> list[dict]:
        return self._all_pages("/api/machines")

    def fields(self) -> list[dict]:
        return self._all_pages("/api/fields")

    def last_measurement(self, machine_id: str) -> dict:
        return self._request(f"/api/machines/{machine_id}/status")["lastMeasurement"] or {}

    def _all_pages(self, path: str) -> list[dict]:
        items, page = [], 0
        while True:
            response = self._request(f"{path}?size=100&page={page}")
            items += response["content"]
            page += 1
            if page >= response["totalPages"]:
                return items

    def _request(self, path: str, body: dict | None = None) -> dict:
        request = urllib.request.Request(
            self._base_url + path,
            data=None if body is None else json.dumps(body).encode(),
            headers={"Content-Type": "application/json"})
        if self._token:
            request.add_header("Authorization", f"Bearer {self._token}")
        try:
            with urllib.request.urlopen(request, timeout=10) as response:
                return json.load(response)
        except urllib.error.HTTPError as error:
            raise SystemExit(f"La API respondió {error.code} en {path}") from error
        except urllib.error.URLError as error:
            raise SystemExit(f"No se pudo conectar con la API en {self._base_url}: {error.reason}") from error
