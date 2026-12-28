"""Every error code the server answers has its own message in the web and the app, so nobody
reads "Algo salió mal" for something they can fix."""

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP_KT = ROOT.parent / "android/app/src/main/java/com/fodorico/turnos/ui/Common.kt"


def server_codes() -> set[str]:
    codes: set[str] = set()
    for path in (ROOT / "app").rglob("*.py"):
        text = path.read_text()
        codes |= set(re.findall(r'HTTPException\(\s*status\.[A-Z_0-9]+,\s*"([a-z_]+)"', text))
        codes |= set(re.findall(r'_unprocessable\(\s*"([a-z_]+)"', text))
    return codes


def test_the_web_has_a_message_for_every_error() -> None:
    script = (ROOT / "app/web/app.js").read_text()
    start = script.index("const ERRORS")
    block = script[start : script.index("\n};", start)]
    known = set(re.findall(r"^\s+([a-z_]+):\s*\"", block, re.M))
    assert sorted(server_codes() - known) == []


def test_the_app_has_a_message_for_every_error() -> None:
    if not APP_KT.exists():
        return
    source = APP_KT.read_text()
    start = source.index("fun errorMessage")
    block = source[start : source.index("return if (id != null)", start)]
    known = set(re.findall(r'"([a-z_]+)"', block))
    assert sorted(server_codes() - known) == []
