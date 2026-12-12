#!/usr/bin/env python3
"""Fetch Lucide (ISC) stroke icons + Simple Icons (CC0) brand marks and
convert them to Android vector drawables in app/src/main/res/drawable/.

Stroke icons  -> ic_lucide_<name>.xml  (transparent fill, black stroke,
                 re-tints via Compose Icon tint like ic_brain.xml)
Brand marks   -> ic_brand_<name>.xml   (filled path, re-tints)

Re-running regenerates every file from source. Hand-edits belong in the
source SVGs, not the generated XML.
"""
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/res/drawable"
LUCIDE_CDN = "https://cdn.jsdelivr.net/npm/lucide-static@latest/icons/{name}.svg"
BRAND_CDN = "https://cdn.jsdelivr.net/npm/simple-icons/icons/{name}.svg"

# Connector-hub UI set. Fallback name tried if the primary 404s (Lucide
# renamed several icons in 2024/25: alert-circle -> circle-alert etc).
LUCIDE = [
    ("plug", ["plug"]), ("plug-zap", ["plug-zap"]), ("unplug", ["unplug"]),
    ("link", ["link"]), ("key-round", ["key-round", "key"]),
    ("shield-check", ["shield-check"]), ("lock", ["lock"]),
    ("eye", ["eye"]), ("eye-off", ["eye-off"]),
    ("refresh-cw", ["refresh-cw", "refresh-ccw"]),
    ("plus", ["plus"]), ("check", ["check"]), ("x", ["x"]),
    ("search", ["search"]), ("trash-2", ["trash-2"]),
    ("arrow-up-right", ["arrow-up-right"]),
    ("globe", ["globe"]), ("smartphone", ["smartphone"]),
    ("message-circle", ["message-circle"]),
    ("send", ["send", "send-horizontal"]),
    ("hash", ["hash"]), ("bell", ["bell"]),
    ("calendar", ["calendar"]), ("mail", ["mail"]),
    ("database", ["database"]), ("cloud", ["cloud"]),
    ("wifi", ["wifi"]), ("zap", ["zap"]), ("power", ["power"]),
    ("star", ["star"]), ("settings", ["settings"]),
    ("sliders-horizontal", ["sliders-horizontal"]),
    ("circle-alert", ["circle-alert", "alert-circle"]),
    ("loader-circle", ["loader-circle", "loader-2", "loader"]),
    ("chevron-right", ["chevron-right"]),
    ("circle-check", ["circle-check", "check-circle-2", "check-circle"]),
    ("history", ["history"]), ("sparkles", ["sparkles"]),
    ("terminal", ["terminal"]), ("code", ["code", "code-xml"]),
    ("git-branch", ["git-branch"]), ("play", ["play"]),
    ("pause", ["pause"]), ("square", ["square"]),
    ("timer", ["timer"]), ("layers", ["layers"]),
    ("layout-grid", ["layout-grid", "grid-2x2"]),
    ("bot", ["bot"]), ("brain", ["brain"]),
]
# ic_discord.xml / ic_github.xml already ship in-tree; don't regenerate.
BRANDS = ["whatsapp", "telegram", "facebook", "instagram", "youtube", "spotify", "x"]


def fetch(url: str) -> str:
    req = urllib.request.Request(url, headers={"User-Agent": "aetheria-icons/1.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read().decode("utf-8")


def local(tag: str) -> str:
    return tag.rsplit("}", 1)[-1]


def f(el, name, default=0.0):
    v = el.get(name)
    return float(v) if v is not None else default


def shape_to_path(el) -> str:
    kind = local(el.tag)
    if kind == "path":
        return el.get("d", "").strip()
    if kind == "line":
        return f"M{f(el,'x1')},{f(el,'y1')} L{f(el,'x2')},{f(el,'y2')}"
    if kind == "circle":
        cx, cy, r = f(el, "cx"), f(el, "cy"), f(el, "r")
        return f"M{cx-r},{cy} a{r},{r} 0 1,0 {2*r},0 a{r},{r} 0 1,0 {-2*r},0"
    if kind == "rect":
        x, y, w, h, rx = f(el, "x"), f(el, "y"), f(el, "width"), f(el, "height"), f(el, "rx")
        if rx <= 0:
            return f"M{x},{y} h{w} v{h} h{-w} Z"
        r = min(rx, w/2, h/2)
        return (f"M{x+r},{y} h{w-2*r} a{r},{r} 0 0 1 {r},{r} v{h-2*r} "
                f"a{r},{r} 0 0 1 {-r},{r} h{-(w-2*r)} a{r},{r} 0 0 1 {-r},{-r} "
                f"v{-(h-2*r)} a{r},{r} 0 0 1 {r},{-r} Z")
    if kind in ("polyline", "polygon"):
        pts = [(float(a), float(b)) for a, b in
               (p.split(",") for p in el.get("points", "").split()) if "," in p]
        if not pts:
            return ""
        d = "M" + " L".join(f"{a},{b}" for a, b in pts)
        return d + (" Z" if kind == "polygon" else "")
    return ""


def svg_paths(svg_text: str) -> list[str]:
    root = ET.fromstring(svg_text)
    return [d for d in (shape_to_path(e) for e in root.iter() if local(e.tag) != "svg") if d]


def vector_doc(paths: list[str], stroke: bool, comment: str) -> str:
    if stroke:
        attrs = ('android:fillColor="@android:color/transparent"\n'
                 '        android:strokeColor="#FF000000"\n'
                 '        android:strokeWidth="2"\n'
                 '        android:strokeLineCap="round"\n'
                 '        android:strokeLineJoin="round"')
    else:
        attrs = 'android:fillColor="#FF000000"'
    body = "\n".join(
        f'    <path\n        {attrs}\n        android:pathData="{d}" />'
        for d in paths)
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            f'<!-- {comment} -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="24dp"\n'
            '    android:height="24dp"\n'
            '    android:viewportWidth="24"\n'
            '    android:viewportHeight="24">\n'
            f'{body}\n</vector>\n')


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    failures: list[str] = []
    made = 0
    for name, candidates in LUCIDE:
        dest = OUT / f"ic_lucide_{name}.xml"
        if dest.exists():
            continue
        got = None
        for cand in candidates:
            try:
                got = fetch(LUCIDE_CDN.format(name=cand))
                used = cand
                break
            except Exception:
                continue
        if got is None:
            failures.append(f"lucide:{name}")
            continue
        paths = svg_paths(got)
        if not paths:
            failures.append(f"lucide:{name} (no paths)")
            continue
        dest.write_text(vector_doc(
            paths, stroke=True,
            comment=f"Lucide '{used}' (ISC license), converted by scripts/gen-lucide-icons.py."))
        made += 1
    for name in BRANDS:
        dest = OUT / f"ic_brand_{name}.xml"
        if dest.exists():
            continue
        try:
            paths = svg_paths(fetch(BRAND_CDN.format(name=name)))
        except Exception:
            failures.append(f"brand:{name}")
            continue
        if not paths:
            failures.append(f"brand:{name} (no paths)")
            continue
        dest.write_text(vector_doc(
            paths, stroke=False,
            comment=f"'{name}' mark, geometry from Simple Icons (CC0), converted by scripts/gen-lucide-icons.py."))
        made += 1
    print(f"generated {made} icons, skipped existing")
    if failures:
        print("FAILED:", ", ".join(failures))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
