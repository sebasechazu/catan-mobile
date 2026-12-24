#!/usr/bin/env python3
"""Arma hosting/public/latest.json con la versión de la app y las notas de hosting/notas.txt."""

import json
import re
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RELEASES = "https://github.com/sebasechazu/ovejas-y-ladrillos/releases/download"


def find(path: str, pattern: str) -> str:
    match = re.search(pattern, (ROOT / path).read_text(encoding="utf-8"))
    if not match:
        raise SystemExit(f"No se encontró {pattern} en {path}")
    return match[1]


name = find("app/build.gradle.kts", r'versionName = "([^"]+)"')
now = datetime.now(timezone.utc)
latest = {
    "appVersion": name,
    "versionCode": int(find("app/build.gradle.kts", r"versionCode = (\d+)")),
    "protocolVersion": int(
        find("core/src/main/kotlin/ovejasyladrillos/core/GameState.kt", r"RULES_VERSION: Int = (\d+)")
    ),
    "protocoloAnteriorHasta": (now + timedelta(days=7)).strftime("%Y-%m-%dT%H:%M:%SZ"),
    "apkUrl": f"{RELEASES}/v{name}/ovejas-y-ladrillos-v{name}.apk",
    "notas": (ROOT / "hosting/notas.txt").read_text(encoding="utf-8").strip(),
    # La fecha es la de Argentina.
    "publicadoEl": now.astimezone(timezone(timedelta(hours=-3))).strftime("%Y-%m-%d"),
}
target = ROOT / "hosting/public/latest.json"
target.parent.mkdir(exist_ok=True)
target.write_text(json.dumps(latest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
