#!/usr/bin/env python3
"""Cosmic Gauntlet geometrisi (sağ el; sol el aynalanır). Birim: piksel. Orijin: kol ucu; +y parmaklara, -x dışa.
Proje kökünden: python3 tools/generate_gauntlet.py"""
import json
from pathlib import Path
OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mini_chaos/geometry"
# renk: [r,g,b,parlar]
PALETTE = {"dark": [20, 15, 34, 0], "plate": [40, 28, 70, 0], "edge": [74, 50, 128, 0],
           "glow": [168, 86, 255, 1], "bright": [236, 205, 255, 1], "core": [255, 255, 255, 2]}
boxes = []


def box(x0, y0, z0, x1, y1, z1, color, rz=0.0, rx=0.0, pivot=None):
    boxes.append({"b": [round(v, 3) for v in (x0, y0, z0, x1, y1, z1)], "c": color, "rz": rz, "rx": rx,
                  "p": [round(v, 3) for v in (pivot or ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2))]})


def band(y0, y1, half, color):
    box(-half, y0, -half, half, y1, -half + .25, color); box(-half, y0, half - .25, half, y1, half, color)
    box(-half, y0, -half + .25, -half + .25, y1, half - .25, color); box(half - .25, y0, -half + .25, half, y1, half - .25, color)


# ön kol zırhı
box(-2.55, -9.2, -2.55, 2.55, -3.0, 2.55, "dark")
box(-3.3, -8.7, -1.9, -2.55, -6.4, 1.9, "plate"); box(-3.45, -8.2, -.9, -3.3, -6.9, .9, "edge")
box(-3.1, -6.0, -1.55, -2.55, -3.6, 1.55, "plate")
for s in (-1, 1):
    z0, z1 = sorted((2.55 * s, 3.15 * s))
    box(-1.9, -8.6, z0, 1.9, -5.0, z1, "plate")
    box(-1.3, -8.0, min(3.15 * s, 3.3 * s), -1.0, -5.6, max(3.15 * s, 3.3 * s), "glow")
    box(1.0, -8.0, min(3.15 * s, 3.3 * s), 1.3, -5.6, max(3.15 * s, 3.3 * s), "glow")
box(2.55, -8.4, -1.6, 3.05, -4.2, 1.6, "plate")
band(-6.25, -5.95, 2.8, "glow"); band(-3.5, -3.2, 2.75, "glow")
# dirsek siperi ve dikenler
box(-3.2, -10.1, -3.2, 3.2, -9.0, 3.2, "plate"); band(-10.25, -10.0, 3.35, "glow")
box(-4.3, -11.3, -.8, -3.1, -8.8, .8, "dark", rz=22); box(-4.45, -11.5, -.3, -3.9, -10.3, .3, "glow", rz=22, pivot=(-3.7, -10.05, 0))
for s in (-1, 1):
    box(-.8, -11.2, 3.0 * s - .45, .8, -9.0, 3.0 * s + .45, "dark", rx=-18 * s)
# bilek
box(-2.95, -3.0, -2.95, 2.95, -1.9, 2.95, "edge"); band(-2.15, -1.9, 3.1, "glow")
# el
box(-2.6, -1.9, -2.55, 2.25, 1.7, 2.55, "dark")
box(-3.15, -1.6, -2.1, -2.6, 1.1, 2.1, "plate"); box(-3.3, -1.0, -1.2, -3.15, .5, 1.2, "edge")
for i, z in enumerate((-1.86, -.62, .62, 1.86)):
    box(-3.45, .85, z - .55, -2.3, 2.1, z + .55, "edge"); box(-3.55, 1.25, z - .25, -3.45, 1.75, z + .25, "bright")
    length = (0, .35, .25, -.35)[i]
    box(-2.45, 1.7, z - .52, -.75, 3.6 + length, z + .52, "dark")
    box(-2.58, 2.2, z - .2, -2.45, 3.3 + length, z + .2, "glow")
    p1 = (-.75, 3.6 + length, z)
    box(-2.25, 3.7 + length, z - .5, -.65, 5.2 + length, z + .5, "plate", rz=-14, pivot=p1)
    box(-2.37, 4.0 + length, z - .18, -2.25, 4.9 + length, z + .18, "glow", rz=-14, pivot=p1)
    p2 = (-.6, 5.2 + length, z)
    box(-1.95, 5.3 + length, z - .46, -.6, 6.7 + length, z + .46, "dark", rz=-32, pivot=p2)
    box(-1.75, 6.7 + length, z - .26, -.8, 7.15 + length, z + .26, "bright", rz=-32, pivot=p2)
# başparmak
box(-1.7, -.9, -3.75, .4, 1.7, -2.55, "dark", rx=-6); box(-1.82, -.3, -3.45, -1.7, 1.3, -2.9, "glow", rx=-6)
box(-1.5, 1.7, -4.05, .1, 3.6, -3.0, "plate", rx=16, pivot=(-.7, 1.7, -3.2))
box(-1.2, 3.55, -3.85, -.2, 4.3, -3.2, "bright", rx=16, pivot=(-.7, 1.7, -3.2))
# çekirdekler: elin sırtında büyük, avuçta küçük
for cx, cy, r, side in ((-3.55, -4.7, 1.85, -1), (2.45, -.1, 1.15, 1)):
    for k in range(8):
        rx = k * 45
        box(cx - .28, cy + r - .38, -r * .42, cx + .28, cy + r, r * .42, "edge", rx=rx, pivot=(cx, cy, 0))
        box(cx + .28 * side - .06, cy + r - .28, -r * .3, cx + .28 * side + .06, cy + r - .12, r * .3, "glow", rx=rx, pivot=(cx, cy, 0))
    for rx in (0, 45):
        box(cx - .14, cy - r * .5, -r * .5, cx + .14, cy + r * .5, r * .5, "core", rx=rx, pivot=(cx, cy, 0))
    w = r * .2
    box(cx + .14 * side - .08, cy - w, -w, cx + .14 * side + .08, cy + w, w, "bright", rx=45, pivot=(cx, cy, 0))
rings = [{"y": -4.6, "radius": 4.55, "tube": .17, "tilt": 17, "spin": 2.4}, {"y": -.9, "radius": 3.95, "tube": .13, "tilt": -27, "spin": -3.1}]
OUT.mkdir(parents=True, exist_ok=True)
(OUT / "gauntlet.json").write_text(json.dumps({"palette": PALETTE, "boxes": boxes, "rings": rings}, separators=(",", ":")))
print(len(boxes), "kutu")
