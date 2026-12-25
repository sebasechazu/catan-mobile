#!/usr/bin/env python3
"""Arma hosting/public/latest.json con la versión de la app y las notas de hosting/notas.txt.

Mira el que está publicado: el plazo de la versión anterior de las reglas se fija cuando cambian, y no se corre con
cada versión de la app. Si cambiaron antes de que venciera el plazo del cambio anterior, no lo arma.
"""

import json
import re
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RELEASES = "https://github.com/sebasechazu/ovejas-y-ladrillos/releases/download"
PUBLISHED = "https://ovejas-y-ladrillos.web.app/latest.json"
FORMAT = "%Y-%m-%dT%H:%M:%SZ"


def find(path: str, pattern: str) -> str:
    match = re.search(pattern, (ROOT / path).read_text(encoding="utf-8"))
    if not match:
        raise SystemExit(f"No se encontró {pattern} en {path}")
    return match[1]


def limit(protocol: int, published: dict, now: datetime) -> str:
    """Hasta cuándo sirve la versión anterior a [protocol]."""
    until = published["protocoloAnteriorHasta"]
    if protocol == published["protocolVersion"]:
        return until
    if now < datetime.strptime(until, FORMAT).replace(tzinfo=timezone.utc):
        raise SystemExit(f"Las reglas ya cambiaron hace poco: hasta {until} no pueden volver a cambiar")
    return (now + timedelta(days=7)).strftime(FORMAT)


def main() -> None:
    name = find("app/build.gradle.kts", r'versionName = "([^"]+)"')
    protocol = int(find("core/src/main/kotlin/ovejasyladrillos/core/GameState.kt", r"RULES_VERSION: Int = (\d+)"))
    now = datetime.now(timezone.utc)
    with urllib.request.urlopen(PUBLISHED, timeout=30) as response:
        published = json.load(response)
    latest = {
        "appVersion": name,
        "versionCode": int(find("app/build.gradle.kts", r"versionCode = (\d+)")),
        "protocolVersion": protocol,
        "protocoloAnteriorHasta": limit(protocol, published, now),
        "apkUrl": f"{RELEASES}/v{name}/ovejas-y-ladrillos-v{name}.apk",
        "notas": (ROOT / "hosting/notas.txt").read_text(encoding="utf-8").strip(),
        # La fecha es la de Argentina.
        "publicadoEl": now.astimezone(timezone(timedelta(hours=-3))).strftime("%Y-%m-%d"),
    }
    target = ROOT / "hosting/public/latest.json"
    target.parent.mkdir(exist_ok=True)
    target.write_text(json.dumps(latest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
