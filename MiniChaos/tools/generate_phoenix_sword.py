#!/usr/bin/env python3
"""Anka Kılıcı (özgün tasarım): kara demir geniş namlu, erimiş damarlar, kanat siperi. Birim: piksel, kabza orijinde."""
import json
from pathlib import Path
OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mini_chaos/geometry"
PALETTE = {"iron": [34, 28, 34, 0], "edge": [104, 38, 28, 0], "gold": [214, 160, 58, 0], "leather": [66, 30, 22, 0],
           "ember": [255, 112, 18, 1], "hot": [255, 224, 130, 1], "ruby": [230, 30, 44, 1]}
boxes = []


def box(x0, y0, z0, x1, y1, z1, color, rz=0.0, pivot=None):
    boxes.append({"b": [round(v, 3) for v in (x0, y0, z0, x1, y1, z1)], "c": color, "rz": rz, "rx": 0,
                  "p": [round(v, 3) for v in (pivot or ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2))]})


box(-.55, -2.6, -.55, .55, 2.0, .55, "leather")
for i in range(4):
    box(-.66, -2.2 + i * 1.1, -.66, .66, -1.85 + i * 1.1, .66, "gold")
box(-.95, -4.0, -.8, .95, -2.6, .8, "gold", rz=45); box(-.45, -3.75, -.9, .45, -2.85, .9, "ruby", rz=45)
box(-1.5, 2.0, -.9, 1.5, 3.4, .9, "gold"); box(-.55, 2.2, -1.02, .55, 3.2, 1.02, "ruby", rz=45)
for s in (-1, 1):
    for i, (length, lift) in enumerate(((3.6, 14), (3.0, 34), (2.2, 56))):
        x0, x1 = sorted((s * 1.3, s * (1.3 + length)))
        y = 2.1 + i * .55
        box(x0, y, -.45 + i * .06, x1, y + .75, .45 - i * .06, "gold", rz=s * lift, pivot=(s * 1.3, y + .4, 0))
        t0, t1 = sorted((s * (1.3 + length - .8), s * (1.3 + length + .25)))
        box(t0, y + .12, -.48 + i * .06, t1, y + .6, .48 - i * .06, "ember", rz=s * lift, pivot=(s * 1.3, y + .4, 0))
for i in range(10):                       # namlu: hafif genişleyip sivrilen dilimler
    y0, y1 = 3.4 + i * 1.6, 3.4 + (i + 1) * 1.6
    w = (1.45, 1.3, 1.25, 1.3, 1.45, 1.55, 1.5, 1.3, .95, .5)[i]
    box(-w, y0, -.32, w, y1, .32, "iron")
    box(-w - .28, y0, -.2, -w, y1, .2, "edge"); box(w, y0, -.2, w + .28, y1, .2, "edge")
    off = (0, .25, .1, -.2, -.28, 0, .26, .18, 0, 0)[i]
    box(off - .17, y0, -.36, off + .17, y1, .36, "hot" if i % 3 == 0 else "ember")
    if i % 2 == 0 and i < 8:
        for s in (-1, 1):
            a, b = sorted((s * (w + .25), s * (w + .75)))
            box(a, y0 + .3, -.12, b, y0 + 1.5, .12, "ember", rz=-s * 24, pivot=(s * (w + .25), y0 + .3, 0))
box(-.34, 19.4, -.24, .34, 20.6, .24, "hot")
(OUT / "phoenix_sword.json").write_text(json.dumps({"palette": PALETTE, "boxes": boxes, "rings": []}, separators=(",", ":")))
print(len(boxes), "kutu")
