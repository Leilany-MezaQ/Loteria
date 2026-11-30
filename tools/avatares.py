"""12 avatares originales de cabeza grande estilo "personaje de consola" con sombreado 3D (pycairo)."""
import cairo, math, sys, os

S = 512
SKIN = {'light': (1.0, 0.86, 0.74), 'fair': (0.98, 0.80, 0.66), 'medium': (0.90, 0.68, 0.50),
        'tan': (0.80, 0.56, 0.38), 'brown': (0.62, 0.40, 0.25), 'dark': (0.42, 0.26, 0.16)}
HAIR = {'brown': (0.40, 0.24, 0.12), 'black': (0.12, 0.10, 0.10), 'blond': (0.96, 0.78, 0.36),
        'red': (0.80, 0.30, 0.12), 'gray': (0.70, 0.70, 0.72), 'dkbrown': (0.24, 0.14, 0.08)}
PASTEL = [(1.0, 0.82, 0.88), (0.86, 0.80, 1.0), (0.80, 0.92, 1.0), (0.82, 1.0, 0.88), (1.0, 0.94, 0.78),
          (0.96, 0.84, 1.0)]

def shade(c, k): return tuple(max(0, min(1, v * k)) for v in c)

AV = [
    dict(skin='fair', hair='brown', style='short', shirt=(0.90, 0.22, 0.28), bg=0),
    dict(skin='medium', hair='black', style='long', shirt=(0.95, 0.45, 0.65), bg=1, lashes=True),
    dict(skin='light', hair='blond', style='spiky', shirt=(0.20, 0.45, 0.90), bg=2, glasses='round'),
    dict(skin='tan', hair='dkbrown', style='bald', shirt=(1.0, 0.55, 0.15), bg=4, mustache=True),
    dict(skin='dark', hair='black', style='bun', shirt=(0.55, 0.30, 0.85), bg=5, lashes=True),
    dict(skin='light', hair='brown', style='pigtails', shirt=(0.10, 0.70, 0.65), bg=3, freckles=True, lashes=True),
    dict(skin='brown', hair='black', style='curly', shirt=(0.30, 0.70, 0.30), bg=4),
    dict(skin='fair', hair='red', style='bob', shirt=(1.0, 0.80, 0.20), bg=1, glasses='square', lashes=True),
    dict(skin='medium', hair='dkbrown', style='pompadour', shirt=(0.70, 0.55, 0.95), bg=0),
    dict(skin='light', hair='gray', style='short', shirt=(0.15, 0.20, 0.45), bg=2, glasses='square', mustache=True),
    dict(skin='tan', hair='brown', style='long', shirt=(1.0, 0.50, 0.45), bg=3, lashes=True),
    dict(skin='dark', hair='black', style='side', shirt=(0.40, 0.75, 1.0), bg=5, grin=True),
]

CX, CY, RX, RY = 256, 232, 118, 134   # cabeza

def face_path(c):
    c.new_path()
    c.move_to(CX - RX, CY - 10)
    c.curve_to(CX - RX, CY - RY * 1.35, CX + RX, CY - RY * 1.35, CX + RX, CY - 10)
    c.curve_to(CX + RX, CY + RY * 0.62, CX + RX * 0.55, CY + RY * 0.98, CX, CY + RY)
    c.curve_to(CX - RX * 0.55, CY + RY * 0.98, CX - RX, CY + RY * 0.62, CX - RX, CY - 10)
    c.close_path()

def radial_fill(c, col, cx, cy, r, hi=1.18, lo=0.80):
    g = cairo.RadialGradient(cx - r * 0.35, cy - r * 0.45, r * 0.1, cx, cy, r * 1.25)
    g.add_color_stop_rgb(0, *shade(col, hi)); g.add_color_stop_rgb(0.55, *col); g.add_color_stop_rgb(1, *shade(col, lo))
    c.set_source(g)

def outline(c, col, w=5):
    c.set_source_rgb(*shade(col, 0.55)); c.set_line_width(w); c.stroke()

def ellipse(c, x, y, rx, ry):
    c.save(); c.translate(x, y); c.scale(rx, ry); c.arc(0, 0, 1, 0, 2 * math.pi); c.restore()

def hair_fill(c, col):
    g = cairo.LinearGradient(0, CY - RY * 1.2, 0, CY + RY * 0.4)
    g.add_color_stop_rgb(0, *shade(col, 1.35)); g.add_color_stop_rgb(0.35, *col); g.add_color_stop_rgb(1, *shade(col, 0.7))
    c.set_source(g)

def hair_shine(c):
    c.save(); c.set_source_rgba(1, 1, 1, 0.28)
    ellipse(c, CX - 38, CY - RY * 0.93, 44, 13); c.fill(); c.restore()

def draw_back_hair(c, a, col):
    st = a['style']
    if st == 'long':
        # dos mechones a los lados hasta los hombros; el borde interior sube por dentro de la cara
        # para que bajo la barbilla no quede pelo (si no, parece barba)
        for sx in (-1, 1):
            c.new_path()
            c.move_to(CX + sx * (RX * 0.55), CY - 70)
            c.curve_to(CX + sx * (RX + 26), CY - 60, CX + sx * (RX + 30), CY + 90, CX + sx * (RX + 18), CY + 190)
            c.line_to(CX + sx * (RX - 22), CY + 196)
            c.curve_to(CX + sx * (RX - 18), CY + 140, CX + sx * (RX - 22), CY + 90, CX + sx * (RX * 0.62), CY + 40)
            c.close_path(); hair_fill(c, col); c.fill_preserve(); outline(c, col, 4)
    if st == 'bun':
        ellipse(c, CX, CY - RY - 38, 52, 46); hair_fill(c, col); c.fill_preserve(); outline(c, col, 4)
    if st == 'pigtails':
        for sx in (-1, 1):
            ellipse(c, CX + sx * (RX + 26), CY + 10, 38, 58); hair_fill(c, col); c.fill_preserve(); outline(c, col, 4)
            ellipse(c, CX + sx * (RX - 4), CY - 34, 14, 12); c.set_source_rgb(1, 0.4, 0.6); c.fill()
    if st == 'bob':
        c.new_path(); c.move_to(CX - RX - 18, CY - 30)
        c.curve_to(CX - RX - 26, CY + 70, CX - RX - 6, CY + 110, CX - RX + 30, CY + 112)
        c.line_to(CX + RX - 30, CY + 112)
        c.curve_to(CX + RX + 6, CY + 110, CX + RX + 26, CY + 70, CX + RX + 18, CY - 30)
        c.close_path(); hair_fill(c, col); c.fill_preserve(); outline(c, col, 4)

def draw_front_hair(c, a, col):
    st = a['style']
    top = CY - RY * 1.02
    HT = CY - 1.35 * RY - 28
    if st == 'bald':
        for sx in (-1, 1):   # patillas a los lados
            ellipse(c, CX + sx * (RX - 8), CY - 18, 16, 34); hair_fill(c, col); c.fill()
        return
    c.new_path()
    if st in ('short', 'side', 'spiky', 'pompadour', 'curly'):
        c.move_to(CX - RX - 6, CY + 6)
        c.curve_to(CX - RX - 16, HT, CX + RX + 16, HT, CX + RX + 6, CY + 6)
        c.line_to(CX + RX - 8, CY - 18)
        if st == 'side':
            c.curve_to(CX + 60, CY - 80, CX - 10, CY - 92, CX - 40, CY - 70)
            c.curve_to(CX - 70, CY - 90, CX - RX + 6, CY - 60, CX - RX + 8, CY - 18)
        else:
            c.curve_to(CX + 70, CY - 70, CX + 20, CY - 82, CX, CY - 72)
            c.curve_to(CX - 30, CY - 86, CX - 80, CY - 70, CX - RX + 8, CY - 18)
        c.close_path()
    elif st in ('long', 'bun', 'pigtails', 'bob'):
        c.move_to(CX - RX - 10, CY + (40 if st in ('long', 'bob') else 0))
        c.curve_to(CX - RX - 18, HT - 4, CX + RX + 18, HT - 4, CX + RX + 10, CY + (40 if st in ('long', 'bob') else 0))
        c.line_to(CX + RX - 12, CY - 10)
        if st == 'bob':
            c.line_to(CX + RX - 16, CY - 62); c.line_to(CX - RX + 16, CY - 62)
        else:
            c.curve_to(CX + 60, CY - 74, CX + 20, CY - 90, CX - 6, CY - 92)
            c.curve_to(CX - 40, CY - 70, CX - 90, CY - 60, CX - RX + 12, CY - 10)
        c.close_path()
    hair_fill(c, col); c.fill_preserve(); outline(c, col, 4)
    if st == 'spiky':
        for i, dx in enumerate([-80, -40, 0, 40, 80]):
            c.new_path(); bx = CX + dx; by = top - 2 + abs(dx) * 0.45
            c.move_to(bx - 30, by + 10); c.line_to(bx + dx * 0.25, by - 44 + abs(dx) * 0.15); c.line_to(bx + 30, by + 10); c.close_path()
            hair_fill(c, col); c.fill_preserve(); outline(c, col, 4)
            c.new_path(); c.move_to(bx - 26, by + 14); c.line_to(bx + 26, by + 14); c.set_source_rgb(*col); c.set_line_width(10); c.stroke()
    if st == 'pompadour':
        ellipse(c, CX - 8, top - 6, 100, 46); hair_fill(c, col); c.fill_preserve(); outline(c, col, 4)
    if st == 'curly':
        import random; rnd = random.Random(3)
        for k in range(16):
            ang = math.pi * (1.05 + k / 15 * 0.9)
            x = CX + math.cos(ang) * (RX + 2); y = CY - 30 + math.sin(ang) * (RY * 0.95)
            ellipse(c, x, y, 30 + rnd.random() * 8, 28); hair_fill(c, col); c.fill_preserve(); outline(c, col, 3)
    hair_shine(c)

def draw(a, path):
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, S, S); c = cairo.Context(surf)
    # fondo circular pastel
    bg = PASTEL[a['bg']]
    g = cairo.RadialGradient(S * 0.38, S * 0.3, 20, S / 2, S / 2, S * 0.6)
    g.add_color_stop_rgb(0, *shade(bg, 1.08)); g.add_color_stop_rgb(1, *shade(bg, 0.86))
    c.arc(S / 2, S / 2, S / 2, 0, 2 * math.pi); c.set_source(g); c.fill()
    c.arc(S / 2, S / 2, S / 2, 0, 2 * math.pi); c.clip()
    skin, hair, shirt = SKIN[a['skin']], HAIR[a['hair']], a['shirt']
    # hombros / playera
    c.new_path(); c.move_to(70, S + 10); c.curve_to(80, 400, 150, 372, 256, 370); c.curve_to(362, 372, 432, 400, 442, S + 10); c.close_path()
    g = cairo.LinearGradient(0, 370, 0, S); g.add_color_stop_rgb(0, *shade(shirt, 1.15)); g.add_color_stop_rgb(1, *shade(shirt, 0.75))
    c.set_source(g); c.fill_preserve(); outline(c, shirt, 5)
    # cuello
    c.new_path(); c.rectangle(CX - 34, CY + 100, 68, 60); c.set_source_rgb(*shade(skin, 0.86)); c.fill()
    c.new_path(); c.move_to(CX - 46, 372); c.curve_to(CX - 30, 404, CX + 30, 404, CX + 46, 372); c.set_source_rgb(*shade(shirt, 0.6)); c.set_line_width(6); c.stroke()
    draw_back_hair(c, a, hair)
    # orejas
    for sx in (-1, 1):
        ellipse(c, CX + sx * (RX - 2), CY + 8, 22, 30); radial_fill(c, skin, CX + sx * RX, CY + 8, 30); c.fill_preserve(); outline(c, skin, 4)
    # cara
    face_path(c); radial_fill(c, skin, CX, CY, RY); c.fill_preserve(); outline(c, skin, 5)
    # sombra del pelo sobre la frente
    if a['style'] != 'bald':
        c.save(); face_path(c); c.clip(); c.set_source_rgba(0, 0, 0, 0.10); ellipse(c, CX, CY - RY * 0.70, RX * 1.05, 52); c.fill(); c.restore()
    # mejillas
    for sx in (-1, 1):
        ellipse(c, CX + sx * 62, CY + 50, 20, 11); c.set_source_rgba(1, 0.35, 0.4, 0.22); c.fill()
    if a.get('freckles'):
        c.set_source_rgba(0.55, 0.3, 0.15, 0.6)
        for sx in (-1, 1):
            for dx, dy in [(-10, 0), (2, -6), (8, 6), (-4, 9)]:
                c.arc(CX + sx * 60 + dx, CY + 44 + dy, 2.6, 0, 2 * math.pi); c.fill()
    # cejas
    for sx in (-1, 1):
        c.new_path(); c.move_to(CX + sx * 62, CY - 32); c.curve_to(CX + sx * 50, CY - 42, CX + sx * 30, CY - 42, CX + sx * 22, CY - 34)
        c.set_source_rgb(*shade(hair if a['style'] != 'bald' else (0.25, 0.15, 0.1), 0.8)); c.set_line_width(9); c.set_line_cap(cairo.LINE_CAP_ROUND); c.stroke()
    # ojos
    for sx in (-1, 1):
        ex, ey = CX + sx * 42, CY + 2
        ellipse(c, ex, ey, 14, 21); c.set_source_rgb(0.12, 0.08, 0.10); c.fill()
        ellipse(c, ex + 4, ey - 8, 5, 6); c.set_source_rgb(1, 1, 1); c.fill()
        if a.get('lashes'):
            c.new_path(); c.move_to(ex + sx * 11, ey - 14); c.line_to(ex + sx * 21, ey - 21)
            c.set_source_rgb(0.12, 0.08, 0.10); c.set_line_width(5); c.stroke()
    # nariz
    c.new_path(); c.move_to(CX - 9, CY + 40); c.curve_to(CX - 4, CY + 50, CX + 6, CY + 50, CX + 11, CY + 40)
    c.set_source_rgb(*shade(skin, 0.62)); c.set_line_width(6); c.stroke()
    # boca
    if a.get('grin'):
        c.new_path(); c.move_to(CX - 36, CY + 70); c.curve_to(CX - 24, CY + 108, CX + 24, CY + 108, CX + 36, CY + 70); c.close_path()
        c.set_source_rgb(0.45, 0.08, 0.12); c.fill_preserve(); c.set_line_width(5); c.set_source_rgb(0.3, 0.05, 0.08); c.stroke()
        c.new_path(); c.rectangle(CX - 28, CY + 72, 56, 10); c.set_source_rgb(1, 1, 1); c.fill()
    else:
        c.new_path(); c.move_to(CX - 28, CY + 74); c.curve_to(CX - 14, CY + 92, CX + 14, CY + 92, CX + 28, CY + 74)
        c.set_source_rgb(0.55, 0.15, 0.18); c.set_line_width(7); c.set_line_cap(cairo.LINE_CAP_ROUND); c.stroke()
    if a.get('mustache'):
        c.new_path(); c.move_to(CX, CY + 58)
        c.curve_to(CX - 22, CY + 50, CX - 50, CY + 58, CX - 54, CY + 76); c.curve_to(CX - 36, CY + 68, CX - 16, CY + 72, CX, CY + 66)
        c.curve_to(CX + 16, CY + 72, CX + 36, CY + 68, CX + 54, CY + 76); c.curve_to(CX + 50, CY + 58, CX + 22, CY + 50, CX, CY + 58)
        c.close_path(); hair_fill(c, HAIR['dkbrown'] if a['hair'] != 'gray' else HAIR['gray']); c.fill()
    if a.get('beard'):
        c.save(); face_path(c); c.clip()
        c.new_path(); c.move_to(CX - RX, CY + 10); c.curve_to(CX - RX + 10, CY + 70, CX - 40, CY + 66, CX - 30, CY + 98)
        c.curve_to(CX - 10, CY + 108, CX + 10, CY + 108, CX + 30, CY + 98); c.curve_to(CX + 40, CY + 66, CX + RX - 10, CY + 70, CX + RX, CY + 10)
        c.line_to(CX + RX, CY + RY + 10); c.line_to(CX - RX, CY + RY + 10); c.close_path()
        c.set_source_rgba(*hair, 0.92); c.fill(); c.restore()
        c.new_path(); c.move_to(CX - 26, CY + 82); c.curve_to(CX - 12, CY + 94, CX + 12, CY + 94, CX + 26, CY + 82)
        c.set_source_rgb(0.55, 0.15, 0.18); c.set_line_width(6); c.stroke()
    draw_front_hair(c, a, hair)
    if a.get('glasses'):
        c.set_source_rgb(0.15, 0.12, 0.2); c.set_line_width(7)
        for sx in (-1, 1):
            c.new_path()
            if a['glasses'] == 'round': c.arc(CX + sx * 42, CY + 2, 32, 0, 2 * math.pi)
            else:
                x, y, w, h, r = CX + sx * 42 - 34, CY - 24, 68, 52, 12
                c.move_to(x + r, y); c.arc(x + w - r, y + r, r, -math.pi / 2, 0); c.arc(x + w - r, y + h - r, r, 0, math.pi / 2)
                c.arc(x + r, y + h - r, r, math.pi / 2, math.pi); c.arc(x + r, y + r, r, math.pi, 1.5 * math.pi); c.close_path()
            c.set_source_rgba(0.7, 0.9, 1, 0.18); c.fill_preserve(); c.set_source_rgb(0.15, 0.12, 0.2); c.stroke()
        c.new_path(); c.move_to(CX - 10, CY - 4); c.line_to(CX + 10, CY - 4); c.stroke()
    surf.write_to_png(path)

if __name__ == '__main__':
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    for i, a in enumerate(AV): draw(a, os.path.join(out, f'big_{i:02d}.png'))
