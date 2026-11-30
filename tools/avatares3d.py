"""
Avatares 3D estilo plastilina (originales), renderizados con raymarching de SDFs en numpy.
Uso: python avatares3d.py <carpeta_salida>   -> 00.png .. 11.png (256x256)
"""
import numpy as np, sys, os
from PIL import Image

RES = 448      # render interno; se reduce a 256 para suavizar bordes
OUT = 256

def lin(c): return (np.array(c, float) / 255.0) ** 2.2
def norm(v): return v / np.linalg.norm(v, axis=-1, keepdims=True)

# ---------------------------------------------------------------- primitivas SDF
def ell(p, c, r):
    q = (p - c) / r
    k0 = np.linalg.norm(q, axis=-1); k1 = np.linalg.norm(q / r, axis=-1)
    return k0 * (k0 - 1.0) / np.maximum(k1, 1e-6)
def sph(p, c, r): return np.linalg.norm(p - c, axis=-1) - r
def cap(p, a, b, r):
    pa, ba = p - a, np.array(b, float) - a
    h = np.clip((pa @ ba) / (ba @ ba), 0, 1)
    return np.linalg.norm(pa - h[:, None] * ba, axis=-1) - r
def torus(p, c, R, r):
    q = p - c
    return np.sqrt((np.sqrt(q[:, 0] ** 2 + q[:, 2] ** 2) - R) ** 2 + q[:, 1] ** 2) - r
def smin(a, b, k):
    h = np.clip(0.5 + 0.5 * (b - a) / k, 0, 1)
    return b * (1 - h) + a * h - k * h * (1 - h)
A = np.array

# ---------------------------------------------------------------- personaje
class Avatar:
    def __init__(s, skin, hair, top, top2, bg, style, outfit='hoodie', lashes=False, glasses=False, mustache=False, seed=0):
        s.skin, s.hair, s.top, s.top2, s.bg = lin(skin), lin(hair), lin(top), lin(top2), bg
        s.style, s.outfit, s.lashes, s.glasses, s.mustache = style, outfit, lashes, glasses, mustache
        rng = np.random.default_rng(seed)
        s.blobs = []
        if style == 'wavy':        # copete ondulado
            for i in range(9):
                a = -2.3 + i * 0.58
                s.blobs.append((A([0.5 * np.cos(a), 0.74 + 0.08 * np.sin(a * 2.3) + 0.05 * rng.random(), 0.0 + 0.25 * np.sin(a)]), 0.2 + 0.05 * rng.random()))
            s.blobs += [(A([-0.22, 0.8, 0.32]), 0.2), (A([0.06, 0.86, 0.36]), 0.22), (A([0.3, 0.78, 0.28]), 0.19), (A([-0.4, 0.66, 0.3]), 0.15)]
        if style == 'curly':
            for i in range(70):
                th = rng.uniform(0, np.pi * 0.62); ph = rng.uniform(0, 2 * np.pi)
                d = A([np.sin(th) * np.cos(ph), np.cos(th), np.sin(th) * np.sin(ph)])
                if d[2] > 0.55 and d[1] < 0.55: continue
                s.blobs.append((A([0, 0.25, -0.02]) + d * A([0.68, 0.82, 0.66]), 0.12 + 0.04 * rng.random()))
        if style == 'spiky':
            for i in range(7):
                x = -0.42 + i * 0.14; z = 0.12 - 0.3 * abs(x)
                base = A([x * 0.85, 0.72, z]); mid = A([x * 1.25, 0.98 - 0.6 * x * x, z - 0.02]); tip = A([x * 1.6, 1.2 - 0.9 * x * x, z - 0.04])
                s.blobs.append(('cap', base, mid, 0.12))
                s.blobs.append(('cap', mid, tip, 0.065))
        if style == 'bun':
            s.blobs.append((A([0, 1.05, -0.18]), 0.25))
        if style == 'pony':
            s.blobs.append((A([0, 0.92, -0.42]), 0.18))

    # pelo: casco recortado para dejar la frente libre
    def hair_d(s, p):
        if s.style == 'bald':
            return np.full(len(p), 9.0)
        shell = ell(p, A([0, 0.24, -0.03]), A([0.655, 0.77, 0.64]))
        front = 0.5 + 0.3 * np.clip(p[:, 2], 0, None) - 0.35 * np.abs(p[:, 0]) ** 2
        if s.style in ('long', 'bob', 'pony', 'bun'):
            front = front - 0.05
        d = np.maximum(shell, -(p[:, 1] - front) * 0.8)
        if s.style in ('long', 'bob'):
            low = -0.55 if s.style == 'bob' else -1.45
            for sx in (-1, 1):   # mechones a los lados (nunca bajo la barbilla)
                side = cap(p, A([sx * 0.6, 0.5, -0.12]), A([sx * (0.66 if s.style == 'bob' else 0.72), low, -0.2]), 0.2)
                d = smin(d, side, 0.12)
            d = smin(d, ell(p, A([0, -0.1 if s.style == 'bob' else -0.6, -0.42]), A([0.62, 0.7 if s.style == 'bob' else 1.0, 0.25])), 0.1)
        for b in s.blobs:
            bd = cap(p, b[1], b[2], b[3]) if isinstance(b[0], str) else sph(p, b[0], b[1])
            d = smin(d, bd, 0.07)
        return d

    def parts(s, p):
        head = ell(p, A([0, 0.22, 0]), A([0.6, 0.72, 0.58]))
        head = smin(head, ell(p, A([0, -0.12, 0.04]), A([0.5, 0.46, 0.5])), 0.18)
        for sx in (-1, 1):
            head = smin(head, ell(p, A([sx * 0.6, 0.12, -0.04]), A([0.12, 0.18, 0.09])), 0.05)
        nose = sph(p, A([0, 0.07, 0.6]), 0.115)
        skin = smin(head, nose, 0.06)
        skin = smin(skin, cap(p, A([0, -0.35, -0.05]), A([0, -0.9, -0.05]), 0.21), 0.08)  # cuello
        torso = ell(p, A([0, -1.72, -0.05]), A([1.3, 1.0, 0.62]))
        if s.outfit == 'hoodie':
            collar = torus(p, A([0, -0.76, 0.0]), 0.34, 0.13)
            torso = np.minimum(torso, np.full(len(p), 9.0))
        elif s.outfit == 'turtle':
            collar = cap(p, A([0, -0.6, -0.04]), A([0, -0.85, -0.04]), 0.27)
        else:
            collar = np.full(len(p), 9.0)
        strings = np.full(len(p), 9.0)
        if s.outfit == 'hoodie':
            for sx in (-1, 1):
                strings = np.minimum(strings, cap(p, A([sx * 0.13, -0.82, 0.42]), A([sx * 0.15, -1.3, 0.56]), 0.028))
        eyes = np.minimum(ell(p, A([-0.21, 0.27, 0.5]), A([0.078, 0.108, 0.058])), ell(p, A([0.21, 0.27, 0.5]), A([0.078, 0.108, 0.058])))
        brows = np.minimum(cap(p, A([-0.33, 0.47, 0.44]), A([-0.11, 0.5, 0.53]), 0.04), cap(p, A([0.33, 0.47, 0.44]), A([0.11, 0.5, 0.53]), 0.04))
        extra = np.full(len(p), 9.0)
        if s.glasses:
            for sx in (-1, 1):
                extra = np.minimum(extra, torus(np.stack([p[:, 0], p[:, 2], p[:, 1]], 1), A([sx * 0.21, 0.62, 0.27]), 0.15, 0.018))
            extra = np.minimum(extra, cap(p, A([-0.07, 0.29, 0.62]), A([0.07, 0.29, 0.62]), 0.018))
        if s.mustache:
            for sx in (-1, 1):
                extra = np.minimum(extra, cap(p, A([sx * 0.03, -0.05, 0.6]), A([sx * 0.2, -0.1, 0.52]), 0.045))
        return dict(skin=skin, torso=torso, collar=collar, strings=strings, eyes=eyes, brows=brows, hair=s.hair_d(p), extra=extra)

    def sdf(s, p):
        d = s.parts(p)
        out = smin(d['torso'], d['collar'], 0.04)
        for k in ('skin', 'strings', 'eyes', 'brows', 'hair', 'extra'):
            out = np.minimum(out, d[k])
        return out

    def albedo(s, p):
        d = s.parts(p)
        keys = list(d.keys()); D = np.stack([d[k] for k in keys], 1)
        idx = np.argmin(D, 1)
        col = np.zeros((len(p), 3)); spec = np.zeros(len(p))
        dark = lin((40, 28, 30))
        for i, k in enumerate(keys):
            m = idx == i
            if not m.any(): continue
            if k == 'skin':
                c = np.repeat(s.skin[None], m.sum(), 0)
                q = p[m]
                nose = np.linalg.norm(q - A([0, 0.07, 0.6]), axis=1) < 0.14
                c[nose] = c[nose] * A([1.08, 0.86, 0.8])
                for sx in (-1, 1):   # mejillas
                    w = np.exp(-(((q[:, 0] - sx * 0.33) / 0.11) ** 2 + ((q[:, 1] + 0.02) / 0.07) ** 2)) * (q[:, 2] > 0.2)
                    c = c * (1 - 0.25 * w[:, None]) + lin((255, 120, 120)) * 0.25 * w[:, None]
                mouth = (q[:, 2] > 0.3) & (np.abs(q[:, 0]) < 0.15) & (np.abs(q[:, 1] - (-0.19 + 1.4 * q[:, 0] ** 2)) < 0.012)
                c[mouth] = lin((90, 30, 35))
                col[m] = c; spec[m] = 0.25
            elif k in ('torso',):
                col[m] = s.top; spec[m] = 0.15
            elif k == 'collar':
                col[m] = s.top2; spec[m] = 0.15
            elif k == 'strings':
                col[m] = lin((60, 60, 70)); spec[m] = 0.3
            elif k == 'eyes':
                col[m] = lin((22, 18, 26)); spec[m] = 1.6
            elif k == 'brows':
                col[m] = s.hair * 0.6 if s.style != 'bald' else lin((50, 35, 30)); spec[m] = 0.1
            elif k == 'hair':
                col[m] = s.hair; spec[m] = 0.55
            elif k == 'extra':
                col[m] = s.hair * 0.8 if s.mustache and not s.glasses else lin((40, 30, 50)); spec[m] = 0.8
        return col, spec

# ---------------------------------------------------------------- render
def render(av, path):
    ys, xs = np.mgrid[0:RES, 0:RES]
    u = (xs + 0.5) / RES * 2 - 1; v = 1 - (ys + 0.5) / RES * 2
    ro = A([0, -0.15, 7.0])
    rd = norm(np.stack([u * 0.205, v * 0.205 + 0.005, -np.ones_like(u)], -1).reshape(-1, 3))
    N = len(rd); t = np.zeros(N); hit = np.zeros(N, bool); alive = np.ones(N, bool)
    for _ in range(110):
        ids = np.where(alive)[0]
        if len(ids) == 0: break
        p = ro + rd[ids] * t[ids, None]
        d = av.sdf(p)
        h = d < 0.0015
        hit[ids[h]] = True; alive[ids[h]] = False
        t[ids] += np.maximum(d, 0.001) * 0.9
        far = t[ids] > 10; alive[ids[far]] = False
    # fondo pastel con degradado radial
    bg = lin(av.bg)
    r = np.sqrt(u ** 2 + (v - 0.15) ** 2).reshape(-1)
    img = bg[None] * (1.12 - 0.3 * r[:, None])
    ids = np.where(hit)[0]
    p = ro + rd[ids] * t[ids, None]
    e = 0.0015
    n = norm(np.stack([av.sdf(p + A([e, 0, 0])) - av.sdf(p - A([e, 0, 0])),
                       av.sdf(p + A([0, e, 0])) - av.sdf(p - A([0, e, 0])),
                       av.sdf(p + A([0, 0, e])) - av.sdf(p - A([0, 0, e]))], 1))
    alb, spec = av.albedo(p)
    L = norm(A([-0.55, 0.7, 0.75])); F = norm(A([0.7, 0.1, 0.6])); R = norm(A([0.4, 0.5, -0.8]))
    # sombra suave
    sh = np.ones(len(p)); ts = np.full(len(p), 0.02)
    for _ in range(40):
        q = p + n * 0.003 + L * ts[:, None]
        d = av.sdf(q)
        sh = np.minimum(sh, np.clip(10 * d / ts, 0, 1)); ts += np.clip(d, 0.01, 0.12)
    # oclusion ambiental
    ao = np.ones(len(p))
    for k, hh in enumerate([0.03, 0.07, 0.13, 0.2]):
        ao -= (hh - av.sdf(p + n * hh)) * (1.6 / (k + 1))
    ao = np.clip(ao, 0.25, 1)
    dif = np.clip(n @ L, 0, 1) * (0.25 + 0.75 * sh)
    fil = np.clip(n @ F, 0, 1)
    rim = np.clip(n @ R, 0, 1) ** 2
    vdir = -rd[ids]
    hv = norm(L[None] + vdir)
    sp = np.clip(np.sum(n * hv, 1), 0, 1) ** 40 * spec * (0.3 + 0.7 * sh)
    sky = 0.5 + 0.5 * n[:, 1]
    col = alb * (1.15 * dif[:, None] + 0.25 * fil[:, None] + (0.32 * sky * ao)[:, None] + 0.35 * rim[:, None] * bg[None] * 2) \
        + sp[:, None] * 0.6
    # subsurface: la piel gana tono calido en zonas de penumbra
    col = col + alb * lin((255, 120, 90)) * (0.12 * (1 - dif) * ao)[:, None]
    img[ids] = col
    img = np.clip(img, 0, 1) ** (1 / 2.2)
    im = Image.fromarray((img.reshape(RES, RES, 3) * 255).astype(np.uint8)).resize((OUT, OUT), Image.LANCZOS)
    mask = Image.new('L', (OUT * 4, OUT * 4), 0)
    from PIL import ImageDraw
    ImageDraw.Draw(mask).ellipse((0, 0, OUT * 4 - 1, OUT * 4 - 1), fill=255)
    out = Image.new('RGBA', (OUT, OUT)); out.paste(im, (0, 0), mask.resize((OUT, OUT), Image.LANCZOS))
    out.save(path, optimize=True)

SKIN = dict(light=(250, 205, 175), fair=(245, 188, 150), medium=(226, 160, 115), tan=(205, 138, 95), brown=(160, 100, 65), dark=(110, 68, 45))
AVATARS = [
    Avatar(SKIN['medium'], (30, 26, 28), (110, 230, 110), (215, 150, 240), (150, 190, 245), 'wavy', 'hoodie', seed=1),
    Avatar(SKIN['fair'], (35, 28, 28), (255, 225, 80), (255, 225, 80), (215, 195, 250), 'long', 'turtle', lashes=True, seed=2),
    Avatar(SKIN['tan'], (30, 26, 28), (110, 230, 110), (215, 150, 240), (250, 200, 220), 'curly', 'hoodie', seed=3),
    Avatar(SKIN['light'], (150, 160, 235), (240, 70, 120), (240, 70, 120), (180, 225, 245), 'spiky', 'turtle', seed=4),
    Avatar(SKIN['medium'], (30, 26, 28), (60, 190, 230), (240, 90, 170), (200, 235, 210), 'bald', 'hoodie', mustache=True, seed=5),
    Avatar(SKIN['dark'], (25, 20, 22), (170, 110, 235), (255, 200, 90), (255, 225, 190), 'bun', 'hoodie', seed=6),
    Avatar(SKIN['light'], (120, 70, 40), (255, 140, 100), (255, 140, 100), (210, 200, 250), 'bob', 'turtle', glasses=True, seed=7),
    Avatar(SKIN['brown'], (28, 22, 22), (255, 180, 60), (90, 160, 240), (180, 225, 245), 'wavy', 'hoodie', seed=8),
    Avatar(SKIN['fair'], (95, 55, 30), (240, 100, 140), (255, 255, 255), (250, 210, 225), 'pony', 'turtle', lashes=True, seed=9),
    Avatar(SKIN['light'], (190, 190, 195), (70, 90, 170), (230, 230, 240), (200, 235, 210), 'wavy', 'hoodie', glasses=True, seed=10),
    Avatar(SKIN['tan'], (70, 40, 25), (120, 210, 200), (120, 210, 200), (255, 225, 190), 'long', 'turtle', seed=11),
    Avatar(SKIN['dark'], (25, 20, 22), (90, 190, 255), (255, 255, 255), (215, 195, 250), 'curly', 'hoodie', seed=12),
]

if __name__ == '__main__':
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    which = [int(x) for x in sys.argv[2].split(',')] if len(sys.argv) > 2 else range(len(AVATARS))
    for i in which:
        render(AVATARS[i], os.path.join(out, f'{i:02d}.png')); print('listo', i, flush=True)
