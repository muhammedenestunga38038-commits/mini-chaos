#!/usr/bin/env python3
"""Muichiro peluş V2: OBJ (dörtgen ağ) + tek doku atlası + 3 yüz dokusu.
Çalıştırma (proje kökünden): python3 tools/generate_muichiro_plush.py
Tasarım koordinatı: +Z öne bakar; dışa aktarırken model -Z'ye çevrilir. 1 birim = 1/16 blok."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter

A = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mini_chaos"
rng = np.random.default_rng(7)
PI = np.pi

REG = {'uni': (0, 640, 256, 896), 'skin': (256, 640, 512, 896), 'white': (512, 640, 768, 896),
       'gold': (768, 640, 896, 768), 'teal': (896, 640, 1024, 768), 'bunny': (768, 768, 896, 896),
       'black': (896, 768, 1024, 896), 'sole': (0, 896, 256, 1024)}
COL = {'uni': (27, 28, 42), 'skin': (250, 226, 214), 'white': (232, 232, 238), 'gold': (190, 152, 80),
       'teal': (84, 150, 158), 'bunny': (206, 226, 241), 'black': (24, 24, 34), 'sole': (22, 23, 35)}

parts = []


def norm(v):
    return v / (np.linalg.norm(v, axis=-1, keepdims=True) + 1e-9)


def reg_uv(name, u, v):
    x0, y0, x1, y1 = REG[name]
    u, v = np.broadcast_arrays(u, v)
    return np.stack([(x0 + 6 + u * (x1 - x0 - 12)) / 1024, (y0 + 6 + v * (y1 - y0 - 12)) / 1024], -1)


def hair_uv(P, u):
    u = np.broadcast_to(u, P.shape[:-1])
    return np.stack([u, np.clip((17.5 - P[..., 1]) / 17.5, .003, .997) * 640 / 1024], -1)


def add(name, P, UV, C, mat='plush', pivot=(0, 0, 0)):
    n = np.cross(np.gradient(P, axis=0), np.gradient(P, axis=1))
    out = norm(P - C)
    length = np.linalg.norm(n, axis=-1, keepdims=True)
    n = n / (length + 1e-9)
    if (n * out).sum() < 0:
        n = -n
    n = np.where(length > 1e-5, n, out)
    parts.append((name, mat, pivot, P, UV, n))


def super_dirs(th, ph, p):
    th, ph = np.broadcast_arrays(th, ph)
    d = np.stack([np.sin(th) * np.sin(ph), np.cos(th), np.sin(th) * np.cos(ph)], -1)
    return d * (np.abs(d) ** p).sum(-1, keepdims=True) ** (-1 / p)


def blob(name, c, r, region='uni', p=2.0, nth=14, nph=22, rot=None):
    th = np.linspace(0, PI, nth)[:, None]
    ph = np.linspace(-PI, PI, nph)[None, :]
    L = super_dirs(th, ph, p) * np.array(r)
    if rot is not None:
        L = L @ rot.T
    add(name, L + np.array(c), reg_uv(region, ph / (2 * PI) + .5, th / PI), np.array(c))


def bez(pts, t):
    p = np.array(pts, float)
    t = t[:, None]
    return (1-t)**3*p[0] + 3*(1-t)**2*t*p[1] + 3*(1-t)*t**2*p[2] + t**3*p[3]


HAIR = ([0, .12, .45, .75, 1], [.45, .85, 1, .72, .03])
TIP = ([0, .12, .45, .72, .9, 1], [.45, .85, 1, .9, .6, .08])
LIMB = ([0, .07, .22, .8, .93, 1], [.15, .75, 1, 1, .85, .2])


def lock(name, pts, w, h, region=None, n=14, m=12, prof=HAIR, uoff=0.0):
    t = np.linspace(0, 1, n)
    S = bez(pts, t)
    tan = norm(np.gradient(S, axis=0))
    O = S - np.stack([0 * t, S[:, 1], np.full(n, -.3)], 1)
    O = norm(O - tan * (O * tan).sum(1)[:, None])
    side = np.cross(tan, O)
    k = np.interp(t, *prof)
    a = np.linspace(0, 2 * PI, m)
    P = (S[:, None] + side[:, None] * (np.cos(a) * (k * w)[:, None])[..., None]
         + O[:, None] * (np.sin(a) * (k * h)[:, None])[..., None])
    UV = hair_uv(P, uoff + a / (2 * PI) * .14) if region is None else reg_uv(region, a / (2 * PI), t[:, None])
    add(name, P, UV, S[:, None], pivot=tuple(pts[0]))


# ---------------- KAFA + YÜZ ----------------
def build_head():
    th = np.linspace(0, PI, 34)[:, None]
    ph = np.linspace(-PI, PI, 49)[None, :]
    c = np.array([0, 10.4, .2])
    P = super_dirs(th, ph, 2.3) * np.array([5.0, 4.3, 4.3]) + c
    P[..., 0] *= 1 + .05 * np.exp(-((P[..., 1] - 8.1) / 1.2) ** 2)   # tombul yanak
    UV = np.stack([(P[..., 0] + 5.4) / 10.8, (15.8 - P[..., 1]) / 10.8], -1)
    UV[P[..., 2] < -.8] = (.02, .02)
    add('head', P, UV, c, mat='face')


# ---------------- SAÇ ----------------
def build_hair():
    c = np.array([0, 11.7, -.35])
    ph = np.linspace(-PI, PI, 57)[None, :]
    s = np.clip((np.abs(ph) - np.radians(58)) / np.radians(32), 0, 1)
    s = s * s * (3 - 2 * s)
    thmax = np.radians(84) + s * np.radians(56)
    th = np.linspace(0, 1, 26)[:, None] * thmax
    P = super_dirs(th, ph, 2.25) * np.array([6.0, 5.4, 5.1]) + c
    add('head_cap', P, hair_uv(P, ph / (2 * PI) + .5), c)

    ys = np.linspace(12.0, 3.6, 18)[:, None]
    ph = np.linspace(np.radians(92), np.radians(268), 33)[None, :]
    rx = np.interp(ys, [3.6, 7, 10, 12], [5.3, 5.5, 5.9, 5.7])
    rz = np.interp(ys, [3.6, 7, 10, 12], [4.1, 4.5, 4.9, 4.8])
    P = np.stack(np.broadcast_arrays(rx * np.sin(ph), ys, rz * np.cos(ph) - .35), -1)
    add('head_backshell', P, hair_uv(P, ph / (2 * PI)), P * [0, 1, 0])

    def back(deg, y_end, grow, w, name, i):
        sn, cs = np.sin(np.radians(deg)), np.cos(np.radians(deg))
        rows = [(5.4, 11.0, 4.5), (6.1, 7.4, 5.3), (5.5, 4.0, 4.9), (6.0, y_end, 5.5)]
        lock(name, [(r * grow * sn, y, z * grow * cs - .35) for r, y, z in rows], w, .55, n=18, prof=TIP, uoff=(i * .093) % .8)
    for i, d in enumerate(np.linspace(102, 258, 8)):
        back(d, .75 + .45 * (i % 2), 1.0, 1.4, f'head_rear_{i}', i)
    for i, d in enumerate(np.linspace(113, 247, 7)):
        back(d, 2.6 + .5 * (i % 2), 1.04, 1.15, f'head_rear_up_{i}', i + 3)

    # ön perçemler: (uç x, uç y, genişlik)
    bangs = [(-4.3, 9.4, .95), (-3.0, 10.9, 1.15), (-1.55, 11.25, 1.1), (-.15, 9.75, .95),
             (1.25, 11.35, 1.1), (2.75, 10.95, 1.15), (4.2, 9.6, .95)]
    for i, (x, y, w) in enumerate(bangs):
        z = .2 + 4.3 * max(.05, 1 - abs(x / 5) ** 2.3 - abs((y - 10.4) / 4.3) ** 2.3) ** (1 / 2.3)
        lock(f'head_bang_{i}', [(x * .35, 16.3, 2.3), (x * .75, 15.2, 5.0), (x * 1.02, 12.9, 5.35),
                                (x, y, z + .4)], w, .42, uoff=i * .11)
    for i, x in enumerate((-3.6, -2.2, -.8, .7, 2.1, 3.5)):
        lock(f'head_bang_in_{i}', [(x * .4, 16.0, 2.0), (x * .8, 15.0, 4.3), (x, 13.4, 4.85),
                                   (x * 1.05, 11.6, 4.45)], 1.0, .3, uoff=i * .13 + .05)

    for s, tag in ((-1, 'l'), (1, 'r')):
        def L(name, pts, w, h, off):
            lock(name, [(s * x, y, z) for x, y, z in pts], w, h, n=18, uoff=off)
        L(f'head_sway_{tag}_1', [(4.5, 14.6, 2.4), (5.6, 11.5, 4.3), (5.0, 8.0, 4.2), (3.7, 4.0, 3.9)], .9, .45, .2)
        L(f'head_sway_{tag}_2', [(5.0, 14.0, .2), (6.5, 10.5, .9), (5.7, 6.0, 1.2), (6.1, 2.4, 1.5)], 1.05, .5, .45)
        L(f'head_sway_{tag}_3', [(5.0, 13.6, -1.6), (6.6, 10.0, -1.2), (5.9, 5.4, -1.3), (6.4, 1.6, -1.0)], 1.25, .55, .65)
        L(f'head_flick_{tag}_1', [(5.0, 14.6, .6), (6.0, 14.0, .8), (6.1, 13.0, .9), (6.9, 12.3, 1.0)], .65, .35, .3)
        L(f'head_flick_{tag}_2', [(5.2, 12.0, -.8), (6.2, 11.2, -.6), (6.1, 10.2, -.4), (6.9, 9.3, -.2)], .7, .4, .55)


# ---------------- TAVŞAN TOKA ----------------
def build_bunny():
    def ry(a):
        return np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])

    def rz(a):
        return np.array([[np.cos(a), -np.sin(a), 0], [np.sin(a), np.cos(a), 0], [0, 0, 1]])
    R = ry(np.radians(34))
    base = np.array([5.05, 12.55, 4.45])

    def piece(off, r, region, tilt=0.0):
        blob('head_bunny', base + R @ np.array(off), r, region, nth=10, nph=14, rot=R @ rz(tilt))
    piece((0, 0, 0), (.9, .72, .36), 'bunny')
    for s in (-1, 1):
        piece((s * .42, 1.02, -.04), (.27, .76, .2), 'bunny', -s * .2)
        piece((s * .32, .06, .34), (.11, .14, .07), 'black')
    piece((0, -.2, .35), (.11, .07, .06), 'black')


# ---------------- GÖVDE ----------------
TC, TR, TP = np.array([0, 4.1, 0]), np.array([3.5, 2.9, 2.7]), 2.5


def torso_z(x, y):
    k = 1 - np.abs(x / TR[0]) ** TP - np.abs((y - TC[1]) / TR[1]) ** TP
    return TR[2] * np.clip(k, .01, 1) ** (1 / TP)


def ring(name, y0, y1, region, grow):
    y = np.linspace(y0, y1, 5)[:, None]
    ph = np.linspace(-PI, PI, 49)[None, :]
    k = 1 - np.abs((y - TC[1]) / TR[1]) ** TP
    r = (k / (np.abs(np.sin(ph) / TR[0]) ** TP + np.abs(np.cos(ph) / TR[2]) ** TP)) ** (1 / TP) * grow
    P = np.stack(np.broadcast_arrays(r * np.sin(ph), y, r * np.cos(ph)), -1)
    add(name, P, reg_uv(region, ph / (2 * PI) + .5, np.linspace(0, 1, 5)[:, None]), P * [0, 1, 0])


def build_body():
    blob('body', TC, TR, 'uni', TP, 24, 40)
    blob('body_hips', (0, 1.7, 0), (3.2, 1.66, 2.75), 'uni', 2.4, 16, 32)
    ring('body_collar', 5.95, 6.55, 'uni', 1.08)
    ring('body_belt', 2.78, 3.34, 'white', 1.035)
    for x in (-.19, .19):   # beyaz yaka şeridi
        xs = np.linspace(x - .11, x + .11, 4)[None, :]
        ys = np.linspace(5.45, 6.5, 9)[:, None]
        X, Y = np.broadcast_arrays(xs, ys)
        Z = np.maximum(torso_z(X, Y) * 1.08, 1.75) + .06
        add('body_trim', np.stack([X, Y, Z], -1), reg_uv('white', xs, (ys - 5.45) / 1.05), np.array([0, 5.8, 0]))
    for y in (4.85, 3.8):
        blob('body_button', (0, y, torso_z(0, y) + .06), (.34, .34, .2), 'gold', nth=10, nph=16)
        blob('body_button', (0, y, torso_z(0, y) + .23), (.19, .19, .08), 'gold', nth=6, nph=12)
    a = np.radians(24)
    rot = np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])
    blob('body_tag', (1.75, 4.75, torso_z(1.75, 4.75) + .03), (.76, .27, .13), 'white', 8, 12, 24, rot)
    bz = torso_z(0, 3.05) * 1.035 + .12
    for c, r in (((0, 3.46, bz), (.66, .12, .13)), ((0, 2.66, bz), (.66, .12, .13)),
                 ((-.56, 3.06, bz), (.12, .5, .13)), ((.56, 3.06, bz), (.12, .5, .13)),
                 ((0, 3.06, bz), (.07, .4, .1))):
        blob('body_buckle', c, r, 'white', 6, 8, 16)

    for s, tag in ((-1, 'l'), (1, 'r')):
        lock(f'arm_{tag}', [(s*2.5, 5.7, .2), (s*3.9, 5.2, .5), (s*4.3, 3.9, 1.0), (s*4.42, 2.85, 1.4)],
             1.15, 1.15, 'uni', 16, 20, LIMB)
        lock(f'arm_{tag}_cuff', [(s*4.37, 3.35, 1.23), (s*4.39, 3.2, 1.3), (s*4.41, 3.0, 1.36), (s*4.43, 2.82, 1.42)],
             1.18, 1.18, 'teal', 5, 20, ([0, .2, .8, 1], [.9, 1, 1, .9]))
        blob(f'arm_{tag}_hand', (s * 4.47, 2.5, 1.55), (.78, .72, .74), 'skin')
        lock(f'leg_{tag}', [(s*1.5, 1.9, .4), (s*2.2, 1.75, 1.8), (s*2.5, 1.66, 3.0), (s*2.6, 1.66, 4.1)],
             1.5, 1.5, 'uni', 14, 24, ([0, .2, 1], [.6, 1, 1]))
        blob(f'leg_{tag}_foot', (s * 2.6, 1.66, 4.15), (1.63, 1.63, 1.12), 'sole', 2.4, 18, 30)


# ---------------- DOKULAR ----------------
def noisy(rgb, strength, sigma=1.0):
    n = gaussian_filter(rng.standard_normal(rgb.shape[:2]), sigma)
    return np.clip(rgb * (1 + strength * n / n.std())[..., None], 0, 255)


def atlas():
    img = np.zeros((1024, 1024, 3))
    y = 17.5 * (1 - (np.arange(640) + .5) / 640)
    stops_y = [0, 2.0, 3.8, 5.8, 7.6, 9.8, 17.5]
    stops = [(182, 232, 230), (160, 218, 218), (105, 172, 183), (59, 108, 130), (36, 60, 84), (23, 24, 39), (23, 24, 39)]
    grad = np.stack([np.interp(y, stops_y, [s[i] for s in stops]) for i in range(3)], -1)
    hair = np.repeat(grad[:, None], 1024, 1)
    streak = gaussian_filter(rng.standard_normal((640, 1024)), (14, .9), mode='wrap')
    hair *= (1 + .065 * streak / streak.std())[..., None]
    hair = noisy(hair, .035, .7)
    hair[:, 2:5] *= .86
    img[:640] = hair
    for name, (x0, y0, x1, y1) in REG.items():
        img[y0:y1, x0:x1] = noisy(np.full((y1 - y0, x1 - x0, 3), COL[name], float), .012 if name == 'skin' else .06)
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).convert('RGBA').save(A / 'textures/entity/muichiro_plush_atlas.png')
    particle = noisy(np.full((16, 16, 3), COL['uni'], float), .1, .5)
    (A / 'textures/block').mkdir(parents=True, exist_ok=True)
    Image.fromarray(particle.astype(np.uint8)).convert('RGBA').save(A / 'textures/block/muichiro_plush_particle.png')


def face(kind):
    S = 2048
    U = S / 10.8
    base = noisy(np.full((S, S, 3), COL['skin'], float), .011, 1.6)
    img = Image.fromarray(base.astype(np.uint8))

    def px(x, y):
        return ((x + 5.4) * U, (15.8 - y) * U)

    def box(x, y, rx, ry):
        a, b = px(x - rx, y + ry), px(x + rx, y - ry)
        return [a[0], a[1], b[0], b[1]]

    blush = Image.new('L', img.size, 0)
    bd = ImageDraw.Draw(blush)
    for s in (-1, 1):
        bd.ellipse(box(s * 3.15, 7.45, .85, .45), fill=170 if kind == 'smile' else 130)
    img = Image.composite(Image.new('RGB', img.size, (240, 150, 156)), img, blush.filter(ImageFilter.GaussianBlur(30)))
    d = ImageDraw.Draw(img)

    def curve(pts, width, color):
        q = [px(*p) for p in pts]
        w = int(width * U)
        d.line(q, fill=color, width=w, joint='curve')
        for x, y in (q[0], q[-1]):
            d.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2], fill=color)

    ink = (24, 23, 36)
    for s in (-1, 1):
        cx, cy = s * 2.33, 8.8
        for i in (-1, 0, 1):
            curve([(s * 3.15 + i * .27 - .07, 7.3), (s * 3.15 + i * .27 + .07, 7.62)], .07, (226, 118, 128))
        curve([(cx - .65, 10.68), (cx, 10.78 + .02), (cx + .65, 10.68 + s * .02)], .11, (52, 45, 62))
        t = np.linspace(-1, 1, 24)
        if kind == 'blink':
            curve([(cx + 1.25 * v, 8.55 + .22 * v * v) for v in t], .25, ink)
            curve([(cx + s * 1.2, 8.76), (cx + s * 1.5, 8.98)], .13, ink)
            continue
        d.ellipse(box(cx, cy - .03, 1.27, 1.08), fill=(250, 250, 252))
        iris = Image.new('L', img.size, 0)
        ImageDraw.Draw(iris).ellipse(box(cx, cy - .02, 1.1, 1.12), fill=255)
        ys = 15.8 - np.arange(S) / U
        cols = [(128, 204, 198), (86, 164, 170), (48, 110, 126), (28, 72, 90)]
        col = np.stack([np.interp(ys, [cy - 1.1, cy - .25, cy + .3, cy + 1.1], [c[i] for c in cols]) for i in range(3)], -1)
        img.paste(Image.fromarray(np.repeat(col[:, None], S, 1).astype(np.uint8)), (0, 0), iris)
        d = ImageDraw.Draw(img)
        d.ellipse(box(cx, cy - .02, 1.1, 1.12), outline=(27, 66, 82), width=int(.11 * U))
        d.ellipse(box(cx, cy - .08, .62, .66), outline=(36, 92, 108), width=int(.1 * U))
        d.ellipse(box(cx, cy - .05, .27, .31), fill=(30, 78, 94))
        for i in range(-4, 5):   # nakış dikiş dokusu
            curve([(cx + i * .17, cy - .98 + .03 * i * i), (cx + i * .11, cy - .62 + .02 * i * i)], .035, (150, 214, 208))
        d.ellipse(box(cx - .46, cy + .34, .29, .29), fill=(255, 255, 255))
        d.ellipse(box(cx + .47, cy - .48, .12, .12), fill=(225, 248, 248))
        curve([(cx + 1.36 * v, cy + 1.02 - .24 * v * v + .05 * v ** 4) for v in t], .31, ink)
        curve([(cx + s * 1.18, cy + .9), (cx + s * 1.43, cy + .55)], .2, ink)
        curve([(cx - .55, cy - 1.22), (cx + .55, cy - 1.22)], .055, (150, 108, 112))
    lip = (132, 72, 82)
    sign = -1 if kind == 'smile' else 1
    curve([(.34 * v, 7.2 + sign * .14 * (1 - v * v)) for v in np.linspace(-1, 1, 12)], .11, lip)
    img.resize((1024, 1024), Image.LANCZOS).convert('RGBA').save(A / f'textures/entity/muichiro_plush_face_{kind}.png')


# ---------------- DIŞA AKTARMA ----------------
def export():
    flip = np.array([-1, 1, -1])
    out = ["# Muichiro plush V2 (quad mesh)", "mtllib muichiro_plush.mtl"]
    names = list(dict.fromkeys(p[0] for p in parts))
    count, quads = 0, 0
    for name in names:
        group = [p for p in parts if p[0] == name]
        pv = np.array(group[0][2]) * flip
        out += [f"o {name}", f"# pivot {name} {pv[0]:.3f} {pv[1]:.3f} {pv[2]:.3f}", f"usemtl {group[0][1]}"]
        for _, _, _, P, UV, N in group:
            rows, cols = P.shape[:2]
            for p, t, n in zip((P * flip).reshape(-1, 3), UV.reshape(-1, 2), (N * flip).reshape(-1, 3)):
                out.append("v %.4f %.4f %.4f\nvt %.5f %.5f\nvn %.3f %.3f %.3f" % (*p, t[0], 1 - t[1], *n))
            for i in range(rows - 1):
                for j in range(cols - 1):
                    q = [count + i * cols + j, count + (i+1) * cols + j, count + (i+1) * cols + j + 1, count + i * cols + j + 1]
                    out.append("f " + " ".join(f"{k+1}/{k+1}/{k+1}" for k in q))
                    quads += 1
            count += rows * cols
    (A / 'models/entity/muichiro_plush.obj').write_text("\n".join(out) + "\n")
    (A / 'models/entity/muichiro_plush.mtl').write_text(
        "newmtl face\nmap_Kd ../../textures/entity/muichiro_plush_face_open.png\n"
        "newmtl plush\nmap_Kd ../../textures/entity/muichiro_plush_atlas.png\n")
    allP = np.concatenate([p[3].reshape(-1, 3) for p in parts])
    print('parça', len(names), 'dörtgen', quads, 'min', allP.min(0).round(2), 'max', allP.max(0).round(2))


build_head()
build_hair()
build_bunny()
build_body()
atlas()
for k in ('open', 'blink', 'smile'):
    face(k)
export()
