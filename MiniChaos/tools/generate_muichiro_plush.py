#!/usr/bin/env python3
"""Muyi premium peluş V5: SDF ile yoğrulmuş dörtgen ağ + işlemeli yüz + dokular.
Proje kökünden: python3 tools/generate_muichiro_plush.py
+Z öne bakar; dışa aktarırken -Z'ye çevrilir. 1 birim ~ 1/16 blok (ölçek Java'da)."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter

A = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mini_chaos"
rng = np.random.default_rng(11)
PI = np.pi
V3 = lambda *a: np.array(a, float)

TILES = ['jacket', 'pants', 'skin', 'white', 'teal', 'gold', 'bunny', 'black', 'pink', 'cream', 'thread']
COL = {'jacket': (54, 68, 108), 'pants': (34, 40, 68), 'skin': (251, 227, 214), 'white': (240, 238, 240),
       'teal': (78, 174, 178), 'gold': (222, 176, 88), 'bunny': (214, 233, 247), 'black': (22, 22, 34),
       'pink': (240, 160, 172), 'cream': (238, 222, 206), 'thread': (58, 70, 112)}


def norm(v):
    return v / (np.linalg.norm(v, axis=-1, keepdims=True) + 1e-9)


def smin(a, b, k):
    h = np.clip(.5 + .5 * (b - a) / k, 0, 1)
    return b * (1 - h) + a * h - k * h * (1 - h)


# ---------------- SDF ----------------
def super_e(c, r, e=2.0):
    c, r = V3(*c), V3(*r)
    return lambda p: ((((np.abs(p - c) / r) ** e).sum(-1)) ** (1 / e) - 1) * r.min()


def ellipsoid(c, r, deg=0.0):
    c, r, a = V3(*c), V3(*r), np.radians(deg)
    R = np.array([[np.cos(a), -np.sin(a), 0], [np.sin(a), np.cos(a), 0], [0, 0, 1]])

    def f(p):
        q = (p - c) @ R
        k0 = np.linalg.norm(q / r, axis=-1)
        k1 = np.linalg.norm(q / r ** 2, axis=-1)
        return k0 * (k0 - 1) / (k1 + 1e-9)
    return f


def cone(a, b, r1, r2):
    a, b = V3(*a), V3(*b)

    def f(p):
        ab = b - a
        t = np.clip((p - a) @ ab / (ab @ ab), 0, 1)
        return np.linalg.norm(p - a - t[..., None] * ab, axis=-1) - (r1 + (r2 - r1) * t)
    return f


def torus(c, axis, R, r, sz=1.0):
    c, n = V3(*c), norm(V3(*axis))

    def f(p):
        q = (p - c) * V3(1, 1, sz)
        h = q @ n
        rad = np.linalg.norm(q - h[..., None] * n, axis=-1)
        return np.hypot(rad - R, h) - r
    return f


def bez(ctrl, n=14):
    t = np.linspace(0, 1, n)[:, None]
    p = np.array(ctrl, float)
    return (1-t)**3*p[0] + 3*(1-t)**2*t*p[1] + 3*(1-t)*t**2*p[2] + t**3*p[3]


def tube(ctrl, radii, flat=1.0, n=14):
    """Yassılaştırılabilen, incelen saç/kurdele tutamı."""
    S = bez(ctrl, n)
    R = np.interp(np.linspace(0, 1, n), np.linspace(0, 1, len(radii)), radii)
    lo, hi = S.min(0) - R.max() - .8, S.max(0) + R.max() + .8

    def f(p):
        out = np.maximum(np.maximum(lo - p, p - hi).max(-1), 0) + .8
        m = ((p >= lo) & (p <= hi)).all(-1)
        q = p[m]
        best = np.full(len(q), 9.0)
        for i in range(n - 1):
            a, ab = S[i], S[i+1] - S[i]
            t = np.clip((q - a) @ ab / (ab @ ab + 1e-9), 0, 1)
            c = a + t[:, None] * ab
            d = q - c
            o = norm(c - np.stack([0 * t, c[:, 1], np.full(len(t), -.2)], 1))
            h = (d * o).sum(1)
            dist = np.sqrt(np.maximum((d * d).sum(1) - h * h, 0) + (flat * h) ** 2) - (R[i] + (R[i+1] - R[i]) * t)
            best = np.minimum(best, dist / (1 + .25 * (flat - 1)))
        out[m] = best
        return out
    return f


def union(*fs, k=0.0):
    def f(p):
        d = fs[0](p)
        for g in fs[1:]:
            d = smin(d, g(p), k) if k else np.minimum(d, g(p))
        return d
    return f


def grad(f, p, e=.03):
    return np.stack([(f(p + V3(*o) * e) - f(p - V3(*o) * e)) / (2 * e) for o in np.eye(3)], -1)


def surface_nets(f, lo, hi, h):
    ax = [np.arange(lo[i], hi[i] + h, h) for i in range(3)]
    G = np.stack(np.meshgrid(*ax, indexing='ij'), -1)
    V = f(G.reshape(-1, 3)).reshape(G.shape[:3])
    ins = V < 0
    shape = np.array(V.shape) - 1
    acc, cnt, quads = np.zeros((*shape, 3)), np.zeros(shape), []
    for a in range(3):
        s0, s1 = [slice(None)] * 3, [slice(None)] * 3
        s0[a], s1[a] = slice(0, -1), slice(1, None)
        s0, s1 = tuple(s0), tuple(s1)
        cross = ins[s0] != ins[s1]
        idx = np.argwhere(cross)
        v0, v1 = V[s0][cross], V[s1][cross]
        pts = G[s0][cross].copy()
        pts[:, a] += v0 / (v0 - v1) * h
        b, c = [i for i in range(3) if i != a]
        cells = []
        for db, dc in ((1, 1), (0, 1), (0, 0), (1, 0)):
            cell = idx.copy()
            cell[:, b] -= db
            cell[:, c] -= dc
            ok = ((cell >= 0) & (cell < shape)).all(1)
            np.add.at(acc, tuple(cell[ok].T), pts[ok])
            np.add.at(cnt, tuple(cell[ok].T), 1)
            cells.append(cell)
        inner = (idx[:, b] > 0) & (idx[:, b] < shape[b]) & (idx[:, c] > 0) & (idx[:, c] < shape[c])
        quads.append(np.stack([x[inner] for x in cells], 1))
    used = cnt > 0
    vid = np.full(shape, -1)
    vid[used] = np.arange(used.sum())
    P = acc[used] / cnt[used][:, None]
    q = np.concatenate(quads)
    Q = vid[q[..., 0], q[..., 1], q[..., 2]]
    for _ in range(2):   # köşeleri gerçek yüzeye oturt
        g = grad(f, P)
        step = (f(P) / ((g * g).sum(-1) + 1e-9))[:, None] * g
        P = P - np.clip(step, -h * .5, h * .5)
    return P, Q, norm(grad(f, P))


# ---------------- ŞEKİL TANIMLARI ----------------
HC, HR = (0, 10.2, .2), (5.0, 4.4, 4.4)
head = union(super_e(HC, HR, 2.25), ellipsoid((-2.7, 8.1, 2.1), (2.1, 1.7, 2.0)),
             ellipsoid((2.7, 8.1, 2.1), (2.1, 1.7, 2.0)), k=1.1)

CAP_C, CAP_R = V3(0, 11.25, -.25), V3(5.75, 5.35, 5.15)


def cap(p):
    d = super_e(CAP_C, CAP_R, 2.25)(p)
    win = np.maximum((np.hypot(p[..., 0] / 4.7, (p[..., 1] - 8.3) / 5.0) - 1) * 4.7, .2 - p[..., 2])
    return -smin(-d, win, .5)


def head_z(x, y):
    x, y = np.broadcast_arrays(x, y)
    a, b = np.full(x.shape, 1.0), np.full(x.shape, 8.0)
    for _ in range(24):
        m = (a + b) / 2
        inside = head(np.stack([x, y, m], -1)) < 0
        a, b = np.where(inside, m, a), np.where(inside, b, m)
    return a


def hair_locks():
    L = []

    def around(deg, rows, radii, flat):
        s, c = np.sin(np.radians(deg)), np.cos(np.radians(deg))
        L.append(tube([(r * s, y, z * c - .25) for r, y, z in rows], radii, flat))
    for d, y, out in zip(np.linspace(104, 256, 7), (1.5, 2.4, 1.0, 1.9, 1.1, 2.6, 1.4), (6.4, 5.9, 6.3, 6.6, 6.2, 5.9, 6.5)):
        around(d, [(5.0, 11.2, 4.2), (6.1, 7.6, 5.1), (5.1, 4.0, 4.6), (out, y, 5.7)], [1.5, 1.55, 1.2, .42], 1.6)
    for d, y in zip(np.linspace(118, 242, 6), (5.2, 4.2, 5.8, 4.6, 6.0, 4.4)):
        around(d, [(5.0, 13.4, 4.4), (6.3, 10.6, 5.3), (5.6, 7.6, 5.0), (6.6, y, 5.7)], [1.0, 1.35, 1.0, .36], 1.7)
    for i, d in enumerate(np.linspace(66, 294, 11)):   # tepe panelleri: dikişli kıvrımlar
        a0 = abs((d + 180) % 360 - 180)
        end = 1.55 + .55 * np.clip((a0 - 70) / 40, 0, 1) + .14 * (i % 2)
        s, c = np.sin(np.radians(d)), np.cos(np.radians(d))
        pts = []
        for th in np.linspace(.14, end, 4):
            u = V3(np.sin(th) * s, np.cos(th), np.sin(th) * c)
            k = (np.abs(u) ** 2.25).sum() ** (-1 / 2.25)
            pts.append(CAP_C + u * k * CAP_R * 1.0)
        L.append(tube(pts, [.35, .95, .9, .22], 2.3))
    bangs = [(-3.9, 10.1, -.4), (-2.15, 10.95, .25), (-.25, 10.15, .45), (1.75, 11.05, -.25), (3.75, 10.2, .4)]
    for x, y, curl in bangs:
        tx = x + curl
        z = float(head_z(tx, y))
        L.append(tube([(x * .3, 16.3, 1.5), (x * .72, 15.6, 4.8), (x * 1.08, 13.0, 5.45), (tx, y, z + .35)],
                      [.7, 1.25, 1.1, .2], 2.0))
    for x, y in ((-3.0, 12.0), (-1.2, 12.2), (.8, 12.1), (2.75, 11.8)):
        L.append(tube([(x * .4, 16.0, 1.3), (x * .8, 15.2, 4.2), (x, 13.8, 4.8), (x * 1.05, y, 4.55)],
                      [.6, 1.0, .85, .2], 2.2))
    for s in (-1, 1):
        def side(pts, radii, flat):
            L.append(tube([(s * x, y, z) for x, y, z in pts], radii, flat, 18))
        side([(4.3, 14.6, 2.4), (5.9, 11.4, 4.0), (5.3, 8.0, 4.5), (3.9, 5.2, 4.0)], [.8, 1.0, .82, .2], 1.7)
        side([(5.0, 13.8, -.4), (6.6, 10.0, -.1), (5.3, 6.2, .2), (6.5, 3.3, .9)], [1.0, 1.25, .95, .34], 1.6)
        side([(4.9, 13.6, -2.1), (6.4, 10.0, -2.3), (5.2, 6.0, -2.2), (6.4, 2.6, -1.9)], [1.1, 1.35, 1.0, .36], 1.6)
        side([(5.2, 12.6, -.6), (6.6, 10.6, -.6), (5.8, 9.1, -.2), (7.15, 8.7, 0)], [.6, .75, .5, .18], 1.5)
    L.append(tube([(.1, 16.2, -.3), (.9, 18.4, -.1), (-.6, 18.7, .3), (-1.0, 17.7, .7)], [.42, .34, .24, .14], 1.2, 18))
    return L


LOCKS = hair_locks()
hair = union(cap, *LOCKS, k=.14)


def grooves(P):
    """Tutamların birleştiği yerlere dikiş oluğu gölgesi + tutam başına hafif ton farkı."""
    d = np.stack([f(P) for f in LOCKS] + [cap(P) + .12])
    order = np.argsort(d, axis=0)[:2]
    a, b = np.take_along_axis(d, order, 0)
    seam = np.exp(-((b - a) / .2) ** 2)
    tone = np.array([1.0, .9, .96])[order[0] % 3]
    return (1 - .36 * seam) * tone

torso = cone((0, 2.6, 0), (0, 5.5, 0), 3.0, 1.95)
arms = [union(cone((s*2.1, 5.35, .1), (s*3.55, 4.3, .55), 1.2, 1.15), cone((s*3.55, 4.3, .55), (s*4.2, 3.0, 1.5), 1.15, 1.05), k=.5)
        for s in (-1, 1)]


def jacket(p):
    t = torso(p * V3(1, 1, 1.18))
    return np.maximum(smin(smin(t, arms[0](p), .45), arms[1](p), .45), 1.35 - p[..., 1])


legs = union(super_e((0, 1.6, -.1), (3.0, 1.65, 2.6), 2.4),
             cone((-1.4, 1.7, .6), (-2.65, 1.65, 3.95), 1.45, 1.6), cone((1.4, 1.7, .6), (2.65, 1.65, 3.95), 1.45, 1.6), k=.35)


def pants(p):
    return np.maximum(np.maximum(legs(p), -p[..., 1]), p[..., 2] - 5.25)


def front_z(f, x, y, lo=.5, hi=8.0):
    for _ in range(30):
        m = (lo + hi) / 2
        lo, hi = (m, hi) if f(V3(x, y, m)[None])[0] < 0 else (lo, m)
    return lo


# (ad, malzeme kutusu, sdf, alt, üst, hücre, tüy)
SHAPES = [
    ('head_skin', 'face', head, (-5.8, 5.4, -4.6), (5.8, 14.9, 5.4), .33, False),
    ('head_hair', 'hair', hair, (-8.2, .2, -7.4), (8.2, 19.2, 6.8), .26, True),
    ('body_jacket', 'jacket', jacket, (-5.8, 1.1, -3.2), (5.8, 7.8, 3.4), .31, True),
    ('leg_pants', 'pants', pants, (-4.8, -.3, -3.2), (4.8, 3.8, 5.6), .31, True),
    ('body_hem', 'teal', torus((0, 1.95, 0), (0, 1, 0), 3.02, .24, 1.18), (-3.6, 1.5, -3), (3.6, 2.4, 3), .18, False),
    ('body_collar', 'white', union(ellipsoid((-1.0, 5.75, 1.75), (1.15, .5, .65), 22), ellipsoid((1.0, 5.75, 1.75), (1.15, .5, .65), -22)),
     (-2.4, 5.0, .8), (2.4, 6.6, 2.7), .2, False),
    ('body_bow', 'teal', union(ellipsoid((-1.0, 5.05, 2.75), (.95, .6, .42), -16), ellipsoid((1.0, 5.05, 2.75), (.95, .6, .42), 16),
                               ellipsoid((0, 5.0, 2.95), (.45, .48, .45)),
                               tube([(-.1, 4.8, 2.9), (-.4, 4.4, 3.1), (-.6, 4.0, 3.15), (-.95, 3.5, 3.0)], [.22, .3, .36], 2.2),
                               tube([(.1, 4.8, 2.9), (.4, 4.4, 3.1), (.6, 4.0, 3.15), (.95, 3.5, 3.0)], [.22, .3, .36], 2.2), k=.12),
     (-2.2, 3.0, 2.0), (2.2, 5.9, 3.8), .17, False),
]
for s, t in ((-1, 'l'), (1, 'r')):
    SHAPES += [
        (f'body_hand_{t}', 'skin', union(ellipsoid((s*4.38, 2.55, 1.85), (.82, .85, .85)), ellipsoid((s*3.85, 2.6, 2.35), (.4, .45, .4)), k=.3),
         (s*4.38 - 1.3, 1.5, .8), (s*4.38 + 1.3, 3.6, 3.1), .2, False),
        (f'body_cuff_{t}', 'teal', torus((s*4.13, 3.14, 1.4), (s*.45, -.82, .5), .98, .3), (s*4.13 - 1.6, 1.8, 0), (s*4.13 + 1.6, 4.4, 2.8), .18, False),
    ]
for y in (3.55, 2.75):
    z = front_z(jacket, 0, y) + .08
    SHAPES.append(('body_button', 'gold', ellipsoid((0, y, z), (.33, .33, .22)), (-.5, y - .5, z - .4), (.5, y + .5, z + .4), .13, False))
# iki küçük turkuaz çiçek toka
for sx, deg in ((5.05, 30), (-5.05, -30)):
    ang = np.radians(deg)
    R = np.array([[np.cos(ang), 0, np.sin(ang)], [0, 1, 0], [-np.sin(ang), 0, np.cos(ang)]])
    c = V3(sx, 12.7, 4.55)
    place = lambda f, c=c, R=R: (lambda p: f((p - c) @ R))
    petals = union(*[ellipsoid((.62 * np.sin(k * 2 * PI / 5), .62 * np.cos(k * 2 * PI / 5), 0), (.42, .56, .24), -k * 72)
                     for k in range(5)], k=.08)
    SHAPES.append(('head_flower', 'teal', place(petals), tuple(c - 1.6), tuple(c + 1.6), .11, False))
    SHAPES.append(('head_flower_core', 'gold', place(ellipsoid((0, 0, .26), (.34, .34, .2))), tuple(c - .8), tuple(c + .8), .09, False))

# tavşan terlikler: ayak ucunu saran krem pati ve iki kulak
for s_, t_ in ((-1, 'l'), (1, 'r')):
    cx = s_ * 2.65
    shoe = ellipsoid((cx, 1.7, 4.85), (1.78, 1.68, 1.35))
    SHAPES.append((f'leg_slipper_{t_}', 'cream', (lambda p, f=shoe: np.maximum(f(p), -p[..., 1])),
                   (cx - 2.2, -.3, 3.2), (cx + 2.2, 3.8, 6.6), .2, True))
    for e in (-1, 1):
        ear = tube([(cx + e * .55, 3.0, 4.9), (cx + e * .75, 3.8, 5.0), (cx + e * .95, 4.3, 5.1), (cx + e * 1.05, 4.7, 5.3)],
                   [.36, .42, .34, .24], 1.5)
        SHAPES.append((f'leg_slipper_ear_{t_}', 'cream', ear, (cx - 1.9, 2.4, 4.2), (cx + 1.9, 5.3, 6.0), .13, False))

parts = []   # ad, malzeme, P, Q, N, köşe UV (dörtgen x 4 x 2)


def tile_uv(tile, a, b):
    i = TILES.index(tile)
    x, y = (i % 4) * 256, (i // 4) * 256
    return np.stack([(x + 8 + np.clip(a, 0, 1) * 240) / 1024, (y + 8 + np.clip(b, 0, 1) * 240) / 1024], -1)


def uv_project(tile, P, Q):
    q = P[Q]
    fn = np.abs(np.cross(q[:, 2] - q[:, 0], q[:, 3] - q[:, 1]))
    ax = fn.argmax(1)
    pair = np.array([[2, 1], [0, 2], [0, 1]])[ax]
    c = np.take_along_axis(q, np.repeat(pair[:, None], 4, 1), 2)
    t = np.abs(np.mod(c / 13, 2) - 1)   # aynalı tekrar
    return tile_uv(tile, t[..., 0], t[..., 1])


def uv_hair(P, Q):
    q = P[Q]
    phi = np.arctan2(q[..., 0], q[..., 2] + .2)
    u = (phi / (2 * PI) + .5) * .98 + .01
    seam = np.ptp(u, axis=1) > .5
    u[seam] = u[seam, :1]
    # her tutamda farklı yükseklikten başlayan geçiş
    y = q[..., 1] + .55 * np.sin(phi * 7 + 1) + .12 * np.sin(phi * 19)
    return np.stack([u, np.clip((19 - y) / 19, .003, .997)], -1)


def uv_face(P, Q):
    q = P[Q]
    uv = np.stack([(q[..., 0] + 5.4) / 10.8, (15.8 - q[..., 1]) / 10.8], -1)
    uv[q[..., 2].mean(1) < -.6] = .02
    return uv


def build_shapes():
    occluders = {'head_skin': [hair, jacket], 'head_hair': [head, jacket], 'body_jacket': [hair, pants, head], 'leg_pants': [jacket]}
    for name, mat, f, lo, hi, h, fuzz in SHAPES:
        P, Q, N = surface_nets(f, lo, hi, h)
        if name in occluders:   # başka parçanın içinde kalan yüzleri at
            hidden = np.zeros(len(P), bool)
            for g in occluders[name]:
                hidden |= g(P) < -.32
            Q = Q[~hidden[Q].all(1)]
            used, Q = np.unique(Q, return_inverse=True)
            P, N, Q = P[used], N[used], Q.reshape(-1, 4)
        if mat == 'hair':
            m, uv = 'hair', uv_hair(P, Q)
        elif mat == 'face':
            m, uv = 'face', uv_face(P, Q)
        else:
            m, uv = 'plush', uv_project(mat, P, Q)
        parts.append((name, m, P, Q, N, uv))
        if fuzz:
            parts.append((name + '_fz', 'hairfuzz' if m == 'hair' else 'fuzz', P + N * .06, Q, N, uv))


def grid(name, mat, P, UV, N):
    r, c = P.shape[:2]
    i = np.arange(r * c).reshape(r, c)
    Q = np.stack([i[:-1, :-1], i[1:, :-1], i[1:, 1:], i[:-1, 1:]], -1).reshape(-1, 4)
    parts.append((name, mat, P.reshape(-1, 3), Q, norm(N.reshape(-1, 3)), UV.reshape(-1, 2)[Q]))


# ---------------- KATMANLI GÖZ, KİRPİK, KAPAK ----------------
EX, EY = 2.15, 8.95


def face_uv(X, Y):
    return np.stack([(X + 5.4) / 10.8, (15.8 - Y) / 10.8], -1)


def head_n(X, Y):
    return norm(grad(head, np.stack([X, Y, head_z(X, Y)], -1)))


def ridge(name, xs, ys, lift, w, h):
    t = np.clip(np.sin(np.linspace(.08, PI - .08, len(xs))) * 2.2, 0, 1)
    a = np.linspace(0, PI, 7)
    X = np.broadcast_to(xs[:, None], (len(xs), 7))
    Y = ys[:, None] + w * np.cos(a)[None] * t[:, None]
    Z = (head_z(xs, ys) + lift)[:, None] + h * np.sin(a)[None]
    N = np.stack([0 * X, np.cos(a)[None] + 0 * X, np.sin(a)[None] + .15 + 0 * X], -1)
    grid(name, 'plush', np.stack([X, Y, Z], -1), tile_uv('black', a[None] / PI + 0 * X, X * 0 + .5), N)


def dot(name, c, r, tile):
    th, ph = np.linspace(0, PI, 7)[:, None], np.linspace(-PI, PI, 11)[None]
    d = np.stack(np.broadcast_arrays(np.sin(th) * np.sin(ph), np.cos(th), np.sin(th) * np.cos(ph)), -1)
    grid(name, 'plush', V3(*c) + d * V3(*r), tile_uv(tile, d[..., 0] * .5 + .5, d[..., 1] * .5 + .5), d / V3(*r))


def build_eyes():
    v = np.linspace(-1, 1, 19)
    for s in (-1,):   # diğer göz göz kırpışla kapalı (yüz dokusunda)
        cx, cy = s * EX, EY
        r, a = np.linspace(0, 1, 7)[:, None], np.linspace(0, 2 * PI, 33)[None]
        X, Y = cx + 1.34 * r * np.cos(a), cy + 1.48 * r * np.sin(a)
        Z = head_z(X, Y) + .03 + .17 * (1 - r ** 2)
        N = head_n(X, Y) + np.stack([(X - cx) * .14, (Y - cy) * .14, 0 * X], -1)
        grid('head_eye', 'face', np.stack([X, Y, Z], -1), face_uv(X, Y), N)
        ridge('head_lash', cx + 1.42 * v, cy + 1.43 - .42 * v * v + .10 * s * v, .05, .17, .11)
        ridge('head_wing', cx + s * np.linspace(1.12, 1.68, 8), cy + np.linspace(1.12, .72, 8), .06, .1, .07)
        for x, y, rad in ((cx - .48, cy + .48, .29), (cx + .5, cy - .5, .13)):
            dot('head_glint', (x, y, float(head_z(x, y)) + .2), (rad, rad * 1.08, .07), 'white')
        for f in range(1, 9):
            c = f / 8
            x = cx + 1.86 * v
            top, bot = cy + 1.8 - .3 * v ** 4, cy - 1.7 + .25 * v ** 4
            line = cy - .35 + .28 * v * v
            for y0, y1 in ((top - c * (top - line), top), (bot, bot + c * (line - bot))):
                q = np.linspace(0, 1, 11)[:, None]
                Y = y0[None] * (1 - q) + y1[None] * q
                X = np.broadcast_to(x, Y.shape)
                lift = .05 + .32 * np.clip(1 - ((X - cx) / 1.86) ** 4, 0, 1) * np.clip(1 - ((Y - cy) / 1.82) ** 4, 0, 1)
                grid(f'head_lid_{f}', 'lid', np.stack([X, Y, head_z(X, Y) + lift], -1), face_uv(X, Y), head_n(X, Y))
            xs = cx + 1.4 * v
            vv = 1.4 * v / 1.86
            ly = (cy + 1.8 - .3 * vv ** 4) * (1 - c) + (cy - .35 + .28 * vv * vv) * c
            lift = .08 + .32 * np.clip(1 - ((xs - cx) / 1.86) ** 4, 0, 1) * np.clip(1 - ((ly - cy) / 1.82) ** 4, 0, 1)
            ridge(f'head_lid_{f}_lash', xs, ly, lift, .14, .08)


def build_slipper_faces():
    for side in (-1, 1):
        x = side * 2.65
        for e in (-1, 1):
            dot('leg_slipper_face', (x + e * .55, 2.0, 6.12), (.17, .2, .1), 'black')
            dot('leg_slipper_face', (x + e * .92, 1.55, 5.98), (.26, .17, .1), 'pink')
            dot('leg_slipper_face', (x + e * .84, 3.95, 5.42), (.13, .44, .09), 'pink')
        dot('leg_slipper_face', (x, 1.62, 6.22), (.15, .11, .1), 'pink')


# ---------------- DOKULAR ----------------
def noisy(rgb, k, sigma=1.0):
    n = gaussian_filter(rng.standard_normal(rgb.shape[:2]), sigma)
    return np.clip(rgb * (1 + k * n / n.std())[..., None], 0, 255)


def fibers(rgb, amount, per_px, down=PI / 2):
    h, w = rgb.shape[:2]
    mask = Image.new('L', (w, h), 128)
    d = ImageDraw.Draw(mask)
    for _ in range(h * w // per_px):
        x, y = rng.random() * w, rng.random() * h
        a, n = down + rng.normal(0, .5), 3 + rng.random() * 6
        d.line([(x, y), (x + np.cos(a) * n, y + np.sin(a) * n)], fill=int(128 + rng.choice((-1, 1)) * (50 + rng.random() * 70)))
    return np.clip(rgb * (1 + amount * (np.array(mask, float) - 128) / 128)[..., None], 0, 255)


def save(arr, name):
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8)).convert('RGBA').save(A / f'textures/entity/muichiro_plush_{name}.png')


def textures():
    atlas = np.zeros((1024, 1024, 3))
    for i, t in enumerate(TILES):
        x, y = (i % 4) * 256, (i // 4) * 256
        soft = t in ('skin', 'black')
        tile = noisy(np.full((256, 256, 3), COL[t], float), .01 if soft else .018)
        atlas[y:y+256, x:x+256] = fibers(tile, .025 if soft else .07, 14)
    save(atlas, 'atlas')
    ys = 19 * (1 - (np.arange(1024) + .5) / 1024)
    stops = [0, 2.0, 4.0, 6.2, 8.6, 11.0, 19]
    cols = [(196, 244, 238), (152, 226, 224), (84, 170, 188), (44, 100, 134), (28, 50, 86), (22, 24, 46), (22, 24, 46)]
    g = np.stack([np.interp(ys, stops, [c[i] for c in cols]) for i in range(3)], -1)
    hairtex = np.repeat(g[:, None], 1024, 1)
    st = gaussian_filter(rng.standard_normal((1024, 1024)), (20, 1.1), mode='wrap')
    hairtex = fibers(noisy(hairtex * (1 + .04 * st / st.std())[..., None], .015, .7), .06, 30)
    save(hairtex, 'hair')
    for tex, name in ((atlas, 'fuzz'), (hairtex, 'hairfuzz')):
        al = Image.new('L', (1024, 1024), 0)
        d = ImageDraw.Draw(al)
        for _ in range(11000):
            x, y = rng.random() * 1024, rng.random() * 1024
            d.line([(x, y), (x + rng.normal(0, 1.2), y + 2 + rng.random() * 3)], fill=255)
        rgba = np.dstack([np.clip(tex * 1.07 + 3, 0, 255), np.array(al)]).astype(np.uint8)
        Image.fromarray(rgba, 'RGBA').save(A / f'textures/entity/muichiro_plush_{name}.png')


def face(kind):
    S = 2048
    U = S / 10.8
    img = Image.fromarray(fibers(noisy(np.full((S, S, 3), COL['skin'], float), .009, 1.6), .028, 34).astype(np.uint8))

    def px(x, y):
        return ((x + 5.4) * U, (15.8 - y) * U)

    def box(x, y, rx, ry):
        a, b = px(x - rx, y + ry), px(x + rx, y - ry)
        return [a[0], a[1], b[0], b[1]]

    blush = Image.new('L', img.size, 0)
    for s in (-1, 1):
        ImageDraw.Draw(blush).ellipse(box(s * 3.35, 7.35, .95, .55), fill=185 if kind == 'smile' else 150)
    img = Image.composite(Image.new('RGB', img.size, (244, 140, 150)), img, blush.filter(ImageFilter.GaussianBlur(36)))
    d = ImageDraw.Draw(img)

    def line(pts, width, color):
        q = [px(*p) for p in pts]
        w = max(1, int(width * U))
        d.line(q, fill=color, width=w, joint='curve')
        for x, y in (q[0], q[-1]):
            d.ellipse([x - w/2, y - w/2, x + w/2, y + w/2], fill=color)
    t = np.linspace(-1, 1, 20)
    for s in (-1, 1):
        cx, cy = s * EX, EY
        for i in (-1, 0, 1):
            line([(s*3.35 + i*.3 - .08, 7.18), (s*3.35 + i*.3 + .08, 7.52)], .075, (224, 104, 122))
        line([(cx + .6*v, 11.0 - .12*v*v - .03*s*v) for v in t], .11, (60, 52, 76))
        if kind == 'lid':
            continue
        if s == 1:   # wink: yukarı kavisli kapalı kirpik
            line([(cx + 1.3 * v, cy + .12 - .55 * v * v) for v in t], .3, (22, 20, 34))
            line([(cx + 1.22, cy - .36), (cx + 1.62, cy - .2)], .17, (22, 20, 34))
            line([(cx + 1.1, cy - .5), (cx + 1.36, cy - .72)], .13, (22, 20, 34))
            continue
        d.ellipse(box(cx, cy, 1.33, 1.47), fill=(255, 253, 250))
        mask = Image.new('L', img.size, 0)
        ImageDraw.Draw(mask).ellipse(box(cx, cy - .04, 1.13, 1.36), fill=255)
        ys = 15.8 - np.arange(S) / U
        cols = [(158, 240, 228), (72, 182, 190), (34, 104, 142), (16, 36, 70)]
        col = np.stack([np.interp(ys, [cy-1.35, cy-.55, cy+.25, cy+1.2], [c[i] for c in cols]) for i in range(3)], -1)
        iris = np.repeat(col[:, None], S, 1)
        # saten nakış: merkezden dışa iplikler
        thr = Image.new('L', img.size, 128)
        td = ImageDraw.Draw(thr)
        for a in np.linspace(0, 2*PI, 150):
            r0 = .25 + rng.random() * .2
            td.line([px(cx + np.cos(a)*r0*1.1, cy + np.sin(a)*r0*1.3), px(cx + np.cos(a)*1.15, cy + np.sin(a)*1.38)],
                    fill=int(128 + rng.uniform(-90, 90)), width=int(.035*U))
        iris = np.clip(iris * (1 + .22 * (np.array(thr, float) - 128) / 128)[..., None], 0, 255)
        img.paste(Image.fromarray(iris.astype(np.uint8)), (0, 0), mask)
        d = ImageDraw.Draw(img)
        d.ellipse(box(cx, cy - .04, 1.13, 1.36), outline=(14, 40, 66), width=int(.12*U))
        d.ellipse(box(cx, cy + .02, .5, .64), fill=(12, 30, 56))
        line([(cx + .72*v, cy - .92 + .3*v*v) for v in t], .13, (196, 252, 240))
        d.ellipse(box(cx - .48, cy + .48, .31, .34), fill=(255, 255, 255))
        d.ellipse(box(cx + .5, cy - .5, .14, .15), fill=(230, 255, 255))
        d.ellipse(box(cx - .62, cy - .3, .07, .07), fill=(255, 255, 255))
        line([(cx + 1.42*v, cy + 1.43 - .42*v*v + .10*s*v) for v in t], .34, (22, 20, 34))
        line([(cx + s*1.12, cy + 1.12), (cx + s*1.68, cy + .72)], .2, (22, 20, 34))
        line([(cx + .62*v, cy - 1.66 + .14*v*v) for v in t], .05, (176, 116, 122))
    lip = (148, 70, 84)
    if kind == 'smile':
        d.pieslice(box(0, 7.25, .42, .42), 0, 180, fill=(190, 82, 100))
        d.ellipse(box(0, 7.0, .2, .12), fill=(240, 140, 150))
    for s in (-1, 1):   # minik "ω" ağız
        line([(s*(.25 + .25*np.cos(a)), 7.28 - .16*np.sin(a)) for a in np.linspace(0, PI, 14)], .085, lip)
    img.resize((1024, 1024), Image.LANCZOS).convert('RGBA').save(A / f'textures/entity/muichiro_plush_face_{kind}.png')


# ---------------- GÖLGE + DIŞA AKTARMA ----------------
def bake_ao():
    solids = [s[2] for s in SHAPES if s[0] in ('head_skin', 'head_hair', 'body_jacket', 'leg_pants', 'head_bunny', 'body_bow', 'body_collar')]
    scene = lambda p: np.minimum(np.minimum.reduce([f(p) for f in solids]), p[:, 1] + .02)
    out = []
    for name, mat, P, Q, N, _ in parts:
        if mat in ('fuzz', 'hairfuzz'):
            out.append(out[-1])
            continue
        if mat == 'lid':   # kapak, altındaki yüzle aynı gölgeyi alır
            P = np.stack([P[:, 0], P[:, 1], head_z(P[:, 0], P[:, 1])], -1)
        occ = 0
        for d, w in ((.3, .4), (.7, .3), (1.3, .2), (2.1, .1)):
            occ = occ + w * np.clip((d - scene(P + N * d)) / d, 0, 1)
        k = .2 if name.startswith(('head_eye', 'head_glint', 'head_lash', 'head_wing', 'head_lid', 'head_skin', 'head_bunny')) else .55
        v = np.clip(1 - k * occ, .5, 1)
        if mat == 'hair':
            v = np.clip(v * grooves(P), .42, 1)
        out.append(v)
    return out


def export():
    ao = bake_ao()
    flip = V3(-1, 1, -1)
    order = {'face': 0, 'lid': 1, 'plush': 2, 'hair': 3, 'fuzz': 4, 'hairfuzz': 5}
    groups = {}
    for i, p in enumerate(parts):
        key = p[0]
        groups.setdefault((order[p[1]], key, p[1]), []).append(i)
    out = ["# Muyi premium plush V5 (quads, AO in vertex colors)", "mtllib muichiro_plush.mtl"]
    nv = nt = 0
    quads = fz = 0
    for (_, name, mat), ids in sorted(groups.items()):
        out += [f"o {name}", f"# pivot {name} 0 0 0", f"usemtl {mat}"]
        for i in ids:
            _, _, P, Q, N, UV = parts[i]
            for p, n, o in zip(P * flip, N * flip, ao[i]):
                out.append("v %.3f %.3f %.3f %.2f %.2f %.2f\nvn %.2f %.2f %.2f" % (*p, o, o, o, *n))
            for k, q in enumerate(Q):
                out += ["vt %.4f %.4f" % (u, 1 - v) for u, v in UV[k]]
                out.append("f " + " ".join(f"{nv+j+1}/{nt+c+1}/{nv+j+1}" for c, j in enumerate(q)))
                nt += 4
            nv += len(P)
            if not name.startswith('head_lid'):
                if 'fuzz' in mat:
                    fz += len(Q)
                else:
                    quads += len(Q)
    (A / 'models/entity/muichiro_plush.obj').write_text("\n".join(out) + "\n")
    tex = {'face': 'face_open', 'lid': 'face_lid', 'plush': 'atlas', 'hair': 'hair', 'fuzz': 'fuzz', 'hairfuzz': 'hairfuzz'}
    (A / 'models/entity/muichiro_plush.mtl').write_text(
        "".join(f"newmtl {m}\nmap_Kd ../../textures/entity/muichiro_plush_{f}.png\n" for m, f in tex.items()))
    allP = np.concatenate([p[2] for p in parts])
    print('dörtgen', quads, 'tüy', fz, 'min', allP.min(0).round(3), 'max', allP.max(0).round(3))


build_shapes()
build_eyes()
build_slipper_faces()
textures()
for k in ('open', 'lid', 'smile'):
    face(k)
export()
