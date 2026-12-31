#!/usr/bin/env python3
"""Dört yetenek için özgün logolar (256 px, saydam zemin). Proje kökünden çalıştır."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mini_chaos/textures/gui"
S = 768
C = S / 2
rng = np.random.default_rng(9)


def layer():
    return Image.new("RGBA", (S, S), (0, 0, 0, 0))


def glow(img, radius, color, strength=1.0):
    a = img.split()[3].filter(ImageFilter.GaussianBlur(radius)).point(lambda v: min(255, int(v * strength)))
    g = Image.new("RGBA", (S, S), color + (0,))
    g.putalpha(a)
    return g


def disc(d, r, fill, cx=C, cy=C):
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=fill)


def orbit(angle, rx, ry, width, color):
    im = layer()
    ImageDraw.Draw(im).ellipse([C - rx, C - ry, C + rx, C + ry], outline=color, width=width)
    return im.rotate(angle, resample=Image.BICUBIC, center=(C, C))


def radial(r, inner, outer, cx=C, cy=C):
    y, x = np.mgrid[0:S, 0:S].astype(float)
    d = np.sqrt((x - cx + r * .3) ** 2 + (y - cy + r * .3) ** 2) / (r * 1.45)
    edge = np.clip(r - np.sqrt((x - cx) ** 2 + (y - cy) ** 2), 0, 1)
    k = np.clip(d, 0, 1)[..., None]
    rgb = np.array(inner) * (1 - k) + np.array(outer) * k
    return Image.fromarray(np.dstack([rgb, edge * 255]).astype(np.uint8), "RGBA")


def star(d, cx, cy, r, color):
    pts = []
    for i in range(8):
        a, rr = i * np.pi / 4, r if i % 2 == 0 else r * .18
        pts.append((cx + rr * np.sin(a), cy - rr * np.cos(a)))
    d.polygon(pts, fill=color)


def save(name, parts):
    img = layer()
    for p in parts:
        img = Image.alpha_composite(img, p)
    img.resize((256, 256), Image.LANCZOS).save(OUT / f"ability_{name}.png")


# Cosmic Atomic: üç yörünge, beyaz-mor çekirdek
rings = [orbit(a, 320, 118, 26, (190, 130, 255, 255)) for a in (0, 60, 120)]
ring = layer()
for r in rings:
    ring = Image.alpha_composite(ring, r)
dots = layer(); d = ImageDraw.Draw(dots)
for a, rr in ((0, 320), (60, 320), (120, 320)):
    t = np.radians(-a)
    disc(d, 30, (255, 255, 255, 255), C + rr * np.cos(t), C + rr * np.sin(t))
core = radial(110, (255, 255, 255), (132, 40, 232))
spark = layer(); star(ImageDraw.Draw(spark), C, C, 205, (245, 232, 255, 235))
save("atomic", [glow(ring, 26, (140, 60, 255), 1.6), ring, glow(core, 40, (190, 110, 255), 1.5), core, spark, dots])

# Hollow Purple: mavi ve kırmızı sarmallar mor küreye dolanır
def swirl(phase, color):
    im = layer(); d = ImageDraw.Draw(im)
    for i in range(160):
        k = i / 159
        a = phase + k * 4.3
        r = 345 - 190 * k
        disc(d, 4 + 34 * k, color + (int(70 + 185 * k),), C + r * np.cos(a), C + r * np.sin(a))
    return im
blue, red = swirl(0, (60, 140, 255)), swirl(np.pi, (255, 64, 110))
orb = radial(185, (244, 214, 255), (74, 6, 150))
veins = layer(); d = ImageDraw.Draw(veins)
for i in range(7):
    a = rng.uniform(0, 6.28); pts = [(C, C)]
    for k in range(1, 6):
        a += rng.uniform(-.7, .7)
        pts.append((C + np.cos(a) * k * 34, C + np.sin(a) * k * 34))
    d.line(pts, fill=(236, 190, 255, 190), width=8, joint="curve")
save("hollow_purple", [glow(blue, 22, (40, 110, 255), 1.3), glow(red, 22, (255, 40, 90), 1.3), blue, red,
                       glow(orb, 45, (170, 60, 255), 1.7), orb, veins])

# Unlimited Blade Works: çapraz kılıçlar, altın dişli, kızıl hale
gear = layer(); d = ImageDraw.Draw(gear)
for i in range(16):
    a = i * np.pi / 8
    d.polygon([(C + np.cos(a + o) * r, C + np.sin(a + o) * r) for o, r in ((-.11, 270), (-.07, 318), (.07, 318), (.11, 270))],
              fill=(214, 164, 72, 255))
d.ellipse([C - 278, C - 278, C + 278, C + 278], outline=(214, 164, 72, 255), width=34)
def sword(angle):
    im = layer(); d = ImageDraw.Draw(im)
    d.polygon([(C, 34), (C + 36, 120), (C + 29, 520), (C - 29, 520), (C - 36, 120)], fill=(206, 212, 224, 255))
    d.polygon([(C, 34), (C + 36, 120), (C + 29, 520), (C, 520)], fill=(150, 156, 176, 255))
    d.line([(C, 110), (C, 505)], fill=(168, 36, 46, 255), width=9)
    d.polygon([(C - 112, 512), (C - 58, 530), (C + 58, 530), (C + 112, 512), (C + 86, 562), (C - 86, 562)], fill=(232, 184, 82, 255))
    d.rectangle([C - 21, 560, C + 21, 672], fill=(110, 24, 32, 255))
    for y in range(578, 668, 26):
        d.line([(C - 21, y), (C + 21, y + 16)], fill=(220, 172, 80, 255), width=8)
    disc(d, 33, (232, 184, 82, 255), C, 696); disc(d, 13, (200, 30, 48, 255), C, 696)
    return im.rotate(angle, resample=Image.BICUBIC, center=(C, C))
a, b = sword(42), sword(-42)
halo = radial(250, (190, 40, 30), (48, 4, 10)); halo.putalpha(halo.split()[3].point(lambda v: int(v * .8)))
save("unlimited_blade_works", [glow(gear, 34, (220, 40, 20), 1.6), halo, gear, glow(a, 14, (0, 0, 0), 2), a,
                               glow(b, 14, (0, 0, 0), 2), b])

# Tengai Shinsei: alev kuyruklu kayalık meteor
flame = layer(); d = ImageDraw.Draw(flame)
head = np.array([C - 70, C + 80])
for i in range(130):
    k = rng.random() ** .8
    off = rng.uniform(-1, 1) * 190 * (1 - k * .75)
    p = head + np.array([1, -1]) * k * 370 + np.array([1, 1]) * off * .71
    r = 96 * (1 - k) + 8
    color = [(255, 232, 150), (255, 150, 30), (222, 66, 12), (130, 22, 8)][min(3, int(k * 3.2 + abs(off) / 150))]
    disc(d, r, color + (215,), *p)
flame = flame.filter(ImageFilter.GaussianBlur(9))
rock_mask = Image.new("L", (S, S), 0); d = ImageDraw.Draw(rock_mask)
pts = [(head[0] + np.cos(a) * r, head[1] + np.sin(a) * r)
       for a, r in ((i * np.pi / 9, 205 * rng.uniform(.86, 1.06)) for i in range(18))]
d.polygon(pts, fill=255)
rock = radial(230, (112, 80, 66), (22, 13, 12), *head)
rock.putalpha(rock_mask)
cracks = layer(); d = ImageDraw.Draw(cracks)
for i in range(9):
    a = i * .71 + rng.uniform(-.3, .3); p = head + rng.uniform(-30, 30, 2); line = [tuple(p)]
    for k in range(7):
        a += rng.uniform(-.8, .8); p = p + np.array([np.cos(a), np.sin(a)]) * 36
        line.append(tuple(p))
    d.line(line, fill=(255, 130, 20, 255), width=17, joint="curve")
    d.line(line, fill=(255, 226, 130, 255), width=6, joint="curve")
cracks.putalpha(Image.composite(cracks.split()[3], Image.new("L", (S, S), 0), rock_mask))
save("tengai_shinsei", [glow(flame, 30, (255, 90, 10), 1.3), flame, glow(rock, 26, (255, 120, 20), 1.8), rock,
                        glow(cracks, 10, (255, 90, 0), 1.6), cracks])
# Anka Formu: alev kanatlı kılıç
wings = layer(); d = ImageDraw.Draw(wings)
for sgn in (-1, 1):
    for i in range(6):
        a = np.radians(-8 - i * 13)
        length = 345 - i * 26
        base = (C + sgn * 40, C + 130 - i * 44)
        tip = (base[0] + sgn * np.cos(a) * length, base[1] + np.sin(a) * length)
        mid = (base[0] + sgn * np.cos(a) * length * .55, base[1] + np.sin(a) * length * .55 - 34)
        color = [(255, 214, 90), (255, 176, 44), (255, 136, 20), (240, 92, 12), (214, 58, 12), (176, 34, 16)][i]
        d.polygon([base, mid, tip, (base[0] + sgn * 26, base[1] + 40)], fill=color + (255,))
blade = layer(); d = ImageDraw.Draw(blade)
d.polygon([(C, 62), (C + 44, 170), (C + 34, 520), (C - 34, 520), (C - 44, 170)], fill=(52, 40, 48, 255))
d.line([(C, 130), (C - 12, 260), (C + 10, 380), (C, 505)], fill=(255, 150, 30, 255), width=16, joint="curve")
d.polygon([(C - 120, 520), (C + 120, 520), (C + 70, 570), (C - 70, 570)], fill=(236, 182, 70, 255))
d.rectangle([C - 22, 570, C + 22, 680], fill=(90, 34, 24, 255))
disc(d, 36, (236, 182, 70, 255), C, 700); disc(d, 17, (230, 30, 48, 255), C, 700); disc(d, 20, (230, 30, 48, 255), C, 545)
save("phoenix", [glow(wings, 34, (255, 90, 0), 1.6), wings, glow(blade, 16, (255, 140, 30), 1.8), blade])

# Dairesel menünün zemini: halkalar, rünler, yıldız uçları
base = layer(); d = ImageDraw.Draw(base)
for r, w, a in ((372, 5, 200), (352, 2, 140), (268, 3, 170), (250, 1, 110), (150, 4, 190), (132, 1, 120)):
    d.ellipse([C - r, C - r, C + r, C + r], outline=(188, 140, 255, a), width=w)
for ring, count, size in ((312, 74, 13), (200, 46, 10)):
    for i in range(count):
        ang = i * 2 * np.pi / count
        cx, cy = C + np.cos(ang) * ring, C + np.sin(ang) * ring
        tang = np.array([-np.sin(ang), np.cos(ang)]); rad = np.array([np.cos(ang), np.sin(ang)])
        for k in range(3):
            p = rng.integers(-1, 2, (2, 2))
            a_ = np.array([cx, cy]) + tang * p[0, 0] * size * .6 + rad * p[0, 1] * size
            b_ = np.array([cx, cy]) + tang * p[1, 0] * size * .6 + rad * p[1, 1] * size
            d.line([tuple(a_), tuple(b_)], fill=(205, 170, 255, 165), width=3)
for i in range(16):
    ang = i * np.pi / 8
    r0, r1 = (132, 250) if i % 2 == 0 else (150, 200)
    d.line([(C + np.cos(ang) * r0, C + np.sin(ang) * r0), (C + np.cos(ang) * r1, C + np.sin(ang) * r1)], fill=(160, 110, 255, 90), width=3)
for i in range(4):
    ang = i * np.pi / 2
    star(d, C + np.cos(ang) * 362, C + np.sin(ang) * 362, 34, (240, 225, 255, 255))
disc(d, 92, (150, 90, 240, 70))
orb = radial(74, (245, 225, 255), (92, 24, 190))
halo_ring = orbit(18, 118, 36, 7, (225, 200, 255, 230))
img = Image.alpha_composite(glow(base, 12, (150, 80, 255), 1.4), base)
for part in (glow(orb, 34, (170, 90, 255), 1.8), orb, halo_ring):
    img = Image.alpha_composite(img, part)
img.resize((512, 512), Image.LANCZOS).save(OUT / "wheel.png")
print("ok")
