"""Makes every texture, model, blockstate and item definition of Arc Energy. Reruns give byte-identical files.

Run: python scripts/make_assets.py
Textures follow the Arc style (gunmetal body, copper coils, brass bands, cyan energy, violet stabilizers): a base color, small
per-pixel grain and a bevel (light top and left, dark bottom and right).
"""
import json
import os
import random
import zlib

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RES = os.path.join(ROOT, "version-26.3", "src", "main", "resources")
ASSETS = os.path.join(RES, "assets", "arc_energy")
MOD = "arc_energy"

METAL = (58, 61, 70)
TRIM = (104, 109, 122)
DARK = (28, 29, 36)
BLACK = (14, 14, 20)
STEEL = (140, 146, 158)
COPPER = (196, 112, 64)
COPPER_D = (132, 70, 40)
BRASS = (200, 160, 60)
CYAN = (46, 196, 214)
CYAN_L = (180, 246, 255)
VIOLET = (150, 80, 220)
AMBER = (240, 170, 50)
GREEN = (70, 210, 110)


def rng(name):
    return random.Random(zlib.crc32(name.encode()))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def fill(img, box, color, grain=5, seed="x"):
    r = rng(seed + str(box))
    d = img.load()
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            g = r.randint(-grain, grain)
            d[x, y] = tuple(max(0, min(255, v + g)) for v in color) + (255,)


def bevel(img, box, color, depth=1, seed="b"):
    fill(img, box, color, seed=seed)
    d = img.load()
    x0, y0, x1, y1 = box
    for i in range(depth):
        for x in range(x0 + i, x1 - i):
            d[x, y0 + i] = shade(color, 1.35) + (255,)
            d[x, y1 - 1 - i] = shade(color, 0.6) + (255,)
        for y in range(y0 + i, y1 - i):
            d[x0 + i, y] = shade(color, 1.2) + (255,)
            d[x1 - 1 - i, y] = shade(color, 0.7) + (255,)
    outline(img, box, shade(color, 0.35))


def outline(img, box, color):
    d = img.load()
    x0, y0, x1, y1 = box
    for x in range(x0, x1):
        d[x, y0] = color + (255,)
        d[x, y1 - 1] = color + (255,)
    for y in range(y0, y1):
        d[x0, y] = color + (255,)
        d[x1 - 1, y] = color + (255,)


def rivets(img, box, color=TRIM):
    d = img.load()
    x0, y0, x1, y1 = box
    for x, y in ((x0 + 2, y0 + 2), (x1 - 3, y0 + 2), (x0 + 2, y1 - 3), (x1 - 3, y1 - 3)):
        d[x, y] = shade(color, 1.4) + (255,)
        d[x + 1, y + 1] = shade(color, 0.5) + (255,)


def panel(n, seed="panel", color=METAL):
    img = Image.new("RGBA", (n, n))
    bevel(img, (0, 0, n, n), color, depth=max(1, n // 16), seed=seed)
    inset = max(2, n // 6)
    bevel(img, (inset, inset, n - inset, n - inset), shade(color, 1.08), depth=1, seed=seed + "i")
    rivets(img, (0, 0, n, n))
    return img


def vent(n, seed="vent"):
    img = panel(n, seed)
    d = ImageDraw.Draw(img)
    m = n // 4
    for y in range(m, n - m, 3 if n <= 16 else 4):
        d.line((m, y, n - m - 1, y), fill=BLACK + (255,))
        d.line((m, y + 1, n - m - 1, y + 1), fill=shade(METAL, 1.4) + (255,))
    return img


def band(n, seed="band"):
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), METAL, seed=seed)
    h = n * 5 // 16
    top = (n - h) // 2
    bevel(img, (0, top, n, top + h), BRASS, depth=max(1, n // 16), seed=seed + "b")
    d = img.load()
    for x in range(3, n, max(4, n // 4)):
        d[x, top + h // 2] = shade(BRASS, 0.5) + (255,)
        d[x - 1, top + h // 2 - 1] = shade(BRASS, 1.5) + (255,)
    return img


def ribs(n, color=COPPER, horizontal=False, seed="ribs"):
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), shade(color, 0.45), seed=seed)
    d = img.load()
    step = max(3, n // 8)
    for i in range(1, n - 1):
        if i % step in (0, 1):
            continue
        for j in range(n):
            if i % step == 2:
                c = shade(color, 1.35)
            elif i % step == step - 1:
                c = shade(color, 0.7)
            else:
                c = color
            x, y = (j, i) if horizontal else (i, j)
            d[x, y] = c + (255,)
    outline(img, (0, 0, n, n), shade(color, 0.3))
    return img


def glow(n, color, seed="glow"):
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), shade(color, 0.55), grain=6, seed=seed)
    inset = max(2, n // 6)
    fill(img, (inset, inset, n - inset, n - inset), color, grain=8, seed=seed + "c")
    c0 = n // 4
    fill(img, (c0, c0, n - c0, n - c0), CYAN_L if color == CYAN else shade(color, 1.4), grain=6, seed=seed + "h")
    outline(img, (0, 0, n, n), shade(color, 0.3))
    return img


def glass(n, seed="glass"):
    img = Image.new("RGBA", (n, n), (150, 215, 235, 6))
    d = img.load()
    for i in range(n):
        d[i, 0] = (205, 235, 245, 255)
        d[0, i] = (205, 235, 245, 255)
        d[i, n - 1] = (95, 140, 160, 255)
        d[n - 1, i] = (95, 140, 160, 255)
    for k in range(n // 4, n * 3 // 4):
        d[k, n - 1 - k] = (235, 250, 255, 40)
    return img


def trim_bar(n, seed="trim"):
    img = Image.new("RGBA", (n, n))
    bevel(img, (0, 0, n, n), shade(METAL, 0.8), depth=max(1, n // 16), seed=seed)
    d = img.load()
    for i in range(n // 4, n * 3 // 4):
        for j in range(n // 3, n * 2 // 3):
            d[j, i] = COPPER_D + (255,)
    return img


def truss(n, seed="truss"):
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), DARK, seed=seed)
    d = ImageDraw.Draw(img)
    for off in (0, 1):
        d.line((0, off, n - 1, n - 1 - (1 - off)), fill=TRIM + (255,))
        d.line((0, n - 1 - off, n - 1, 1 - off), fill=TRIM + (255,))
    outline(img, (0, 0, n, n), shade(METAL, 0.6))
    return img


def console(n, seed="console"):
    img = panel(n, seed)
    d = ImageDraw.Draw(img)
    m = n // 6
    d.rectangle((m, m, n - m - 1, n // 2), fill=BLACK + (255,), outline=TRIM + (255,))
    d.rectangle((m + 2, m + 2, n // 2, n // 2 - 2), fill=CYAN + (255,))
    for i in range(3):
        d.rectangle((n // 2 + 3 + i * 3, m + 3, n // 2 + 4 + i * 3, n // 2 - 3), fill=(VIOLET, AMBER, GREEN)[i] + (255,))
    for i in range(4):
        d.rectangle((m + i * 5, n * 2 // 3, m + 3 + i * 5, n * 2 // 3 + 3), fill=TRIM + (255,), outline=BLACK + (255,))
    return img


def pipe(n, seed="pipe"):
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), DARK, seed=seed)
    top = n // 3
    bevel(img, (0, top, n, n - top), COPPER, depth=max(1, n // 16), seed=seed + "p")
    d = img.load()
    for x in range(2, n, max(5, n // 3)):
        for y in range(top, n - top):
            d[x, y] = shade(COPPER, 0.6) + (255,)
    return img


def ore(base, crystal, name):
    img = Image.new("RGBA", (16, 16))
    fill(img, (0, 0, 16, 16), base, grain=7, seed=name)
    r = rng(name)
    d = img.load()
    for _ in range(5):
        cx, cy = r.randint(2, 13), r.randint(2, 13)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)) if r.random() < 0.6 else ((0, 0), (1, 0), (0, 1)):
            x, y = cx + dx, cy + dy
            if 0 <= x < 16 and 0 <= y < 16:
                d[x, y] = shade(crystal, 0.85 + r.random() * 0.3) + (255,)
        d[cx, cy] = shade(crystal, 1.5) + (255,)
    return img


def coil_block(n=16):
    img = ribs(n, COPPER, horizontal=True, seed="coilblock")
    d = img.load()
    for i in range(n):
        d[i, 0] = shade(METAL, 1.1) + (255,)
        d[i, n - 1] = shade(METAL, 0.8) + (255,)
    return img


def frame_block(n=16):
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), DARK, seed="frame")
    bevel(img, (0, 0, n, n), shade(VIOLET, 0.55), depth=1, seed="frame2")
    fill(img, (3, 3, n - 3, n - 3), BLACK, grain=2, seed="frame3")
    glow_box = (5, 5, n - 5, n - 5)
    fill(img, glow_box, VIOLET, grain=10, seed="frame4")
    return img


def bus_block(n=16):
    img = panel(n, "bus")
    d = ImageDraw.Draw(img)
    d.rectangle((4, 4, n - 5, n - 5), fill=BLACK + (255,), outline=TRIM + (255,))
    d.rectangle((6, 6, n - 7, n - 7), fill=CYAN + (255,))
    d.rectangle((7, 7, n - 8, n - 8), fill=CYAN_L + (255,))
    return img


def machine_side(n=16, seed="mside", accent=COPPER):
    img = panel(n, seed)
    d = ImageDraw.Draw(img)
    d.rectangle((3, n - 5, n - 4, n - 4), fill=accent + (255,))
    return img


def machine_front(kind):
    img = panel(16, kind + "front")
    d = ImageDraw.Draw(img)
    d.rectangle((3, 3, 12, 9), fill=BLACK + (255,), outline=TRIM + (255,))
    color = CYAN if kind == "pulverizer" else VIOLET
    d.rectangle((4, 4, 11, 8), fill=shade(color, 0.5) + (255,))
    d.rectangle((5, 5, 7, 7), fill=color + (255,))
    for i in range(3):
        d.rectangle((3 + i * 4, 11, 5 + i * 4, 13), fill=TRIM + (255,), outline=BLACK + (255,))
    return img


def machine_top(kind):
    img = panel(16, kind + "top", shade(METAL, 1.1))
    d = ImageDraw.Draw(img)
    if kind == "pulverizer":
        d.ellipse((4, 4, 11, 11), fill=BLACK + (255,), outline=COPPER + (255,))
        d.ellipse((6, 6, 9, 9), fill=STEEL + (255,))
    else:
        d.rectangle((4, 4, 11, 11), fill=BLACK + (255,), outline=COPPER + (255,))
        d.rectangle((6, 6, 9, 9), fill=VIOLET + (255,))
    return img


def controller_front(kind):
    img = console(16, kind)
    d = ImageDraw.Draw(img)
    accent = AMBER if kind == "reactor" else CYAN
    d.rectangle((2, 1, 13, 1), fill=accent + (255,))
    return img


def pylon_part(kind):
    img = panel(16, "pylon" + kind)
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 15, 2), fill=BRASS + (255,))
    d.rectangle((0, 13, 15, 15), fill=BRASS + (255,))
    if kind == "crown":
        d.rectangle((5, 5, 10, 10), fill=CYAN + (255,), outline=BLACK + (255,))
        d.rectangle((7, 7, 8, 8), fill=CYAN_L + (255,))
    elif kind == "mast":
        d.rectangle((6, 3, 9, 12), fill=COPPER + (255,), outline=COPPER_D + (255,))
    else:
        d.rectangle((4, 5, 11, 10), fill=BLACK + (255,), outline=TRIM + (255,))
        d.rectangle((6, 6, 9, 9), fill=AMBER + (255,))
    return img


def save(img, *path):
    full = os.path.join(ASSETS, *path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


def write(obj, *path, base=None):
    full = os.path.join(base or RES, *path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def item_icon(name, draw):
    img = Image.new("RGBA", (16, 16))
    draw(ImageDraw.Draw(img), img)
    save(img, "textures", "item", name + ".png")


def dust(color, name):
    def draw(d, img):
        r = rng(name)
        px = img.load()
        cells = [(5, 9), (6, 8), (7, 7), (8, 7), (9, 8), (10, 9), (4, 10), (11, 10), (5, 11), (6, 11), (7, 10), (8, 10), (9, 11), (10, 11), (7, 9), (8, 9)]
        for x, y in cells:
            px[x, y] = shade(color, 0.8 + r.random() * 0.4) + (255,)
        for x, y in ((7, 8), (8, 8), (7, 9)):
            px[x, y] = shade(color, 1.4) + (255,)
        for x, y in ((6, 12), (7, 12), (8, 12), (9, 12), (10, 12)):
            px[x, y] = shade(color, 0.5) + (255,)
    item_icon(name, draw)


def crystal(color, name, prism=False):
    def draw(d, img):
        if prism:
            d.polygon([(8, 2), (13, 8), (8, 14), (3, 8)], fill=shade(color, 0.8) + (255,), outline=shade(color, 0.4) + (255,))
            d.polygon([(8, 2), (13, 8), (8, 8)], fill=shade(color, 1.3) + (255,))
            d.polygon([(8, 4), (10, 8), (8, 11), (6, 8)], fill=shade(color, 1.1) + (255,))
        else:
            d.polygon([(8, 1), (11, 5), (10, 14), (6, 14), (5, 5)], fill=shade(color, 0.8) + (255,), outline=shade(color, 0.4) + (255,))
            d.polygon([(8, 1), (11, 5), (8, 6)], fill=shade(color, 1.4) + (255,))
            d.line((8, 6, 8, 13), fill=shade(color, 1.2) + (255,))
    item_icon(name, draw)


def rod():
    def draw(d, img):
        d.rectangle((6, 1, 9, 14), fill=METAL + (255,), outline=BLACK + (255,))
        d.rectangle((7, 2, 8, 13), fill=CYAN + (255,))
        d.rectangle((7, 4, 8, 6), fill=CYAN_L + (255,))
        d.rectangle((5, 1, 10, 2), fill=BRASS + (255,))
        d.rectangle((5, 13, 10, 14), fill=BRASS + (255,))
    item_icon("charged_arc_fuel_rod", draw)


def slag():
    def draw(d, img):
        r = rng("slag")
        px = img.load()
        for y in range(5, 13):
            for x in range(3, 13):
                if (x - 7.5) ** 2 / 20 + (y - 9) ** 2 / 14 < 1 and r.random() < 0.92:
                    c = r.choice([DARK, METAL, shade(METAL, 0.7)])
                    px[x, y] = c + (255,)
        for x, y in ((6, 8), (9, 10), (8, 7)):
            px[x, y] = shade(VIOLET, 0.8) + (255,)
    item_icon("depleted_resonance_slag", draw)


def linker_tool():
    """A handheld linker: gunmetal grip, copper coil, a brass emitter head with a cyan tip, pixel by pixel on 32 x 32."""
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    def put(x, y, c):
        if 0 <= x < 32 and 0 <= y < 32:
            px[x, y] = tuple(c) + (255,)
    # the shaft runs from the bottom left to the top right
    for i in range(0, 19):
        x, y = 6 + i, 25 - i
        for w in (-1, 0, 1):
            put(x + w, y, METAL if w == 0 else DARK)
            put(x, y + w, METAL if w == 0 else DARK)
        put(x, y - 1, shade(METAL, 1.4))
    # the grip: ribbed, with a brass cap
    for i in range(0, 7):
        x, y = 4 + i, 27 - i
        for w in (-1, 0, 1):
            put(x + w, y, shade(TRIM, 0.7 if i % 2 else 1.0))
            put(x, y + w, shade(TRIM, 0.7 if i % 2 else 1.0))
    for dx, dy in ((2, 29), (3, 28), (3, 29), (2, 28)):
        put(dx, dy, BRASS)
    # the copper coil around the middle of the shaft
    for i in range(9, 16):
        x, y = 6 + i, 25 - i
        c = COPPER if i % 2 else COPPER_D
        for w in (-2, -1, 0, 1, 2):
            put(x + w, y + w * 0 - 0, c) if False else None
        put(x - 2, y, c); put(x + 2, y, c); put(x, y - 2, c); put(x, y + 2, c)
        put(x - 1, y - 1, shade(c, 1.2)); put(x + 1, y + 1, shade(c, 0.8))
    # the emitter head
    for dx in range(-3, 4):
        for dy in range(-3, 4):
            if abs(dx) + abs(dy) <= 4:
                put(25 + dx, 6 + dy, BRASS if abs(dx) + abs(dy) >= 3 else BLACK)
    for dx, dy in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)):
        put(25 + dx, 6 + dy, CYAN)
    put(25, 6, CYAN_L)
    put(26, 5, CYAN_L)
    save(img, "textures", "item", "pylon_linker.png")


def linker():
    def draw(d, img):
        d.line((3, 13, 10, 6), fill=METAL + (255,), width=3)
        d.line((3, 13, 10, 6), fill=TRIM + (255,), width=1)
        d.rectangle((9, 2, 13, 6), fill=BLACK + (255,), outline=BRASS + (255,))
        d.rectangle((10, 3, 12, 5), fill=CYAN + (255,))
        d.rectangle((2, 12, 4, 14), fill=COPPER + (255,))
    item_icon("pylon_linker", draw)


def book():
    def draw(d, img):
        d.rectangle((3, 2, 12, 14), fill=(40, 46, 66, 255), outline=BLACK + (255,))
        d.rectangle((3, 2, 4, 14), fill=METAL + (255,))
        d.rectangle((6, 4, 11, 8), fill=BLACK + (255,), outline=BRASS + (255,))
        d.rectangle((8, 5, 9, 7), fill=CYAN + (255,))
        d.rectangle((6, 10, 11, 11), fill=COPPER + (255,))
    item_icon("guide_book", draw)


def clear_glass(n):
    """The formed window: nothing to see but a few glints, so the core shows through."""
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    d = img.load()
    for k in range(n // 4, n * 3 // 4):
        d[k, n - 1 - k] = (235, 250, 255, 26)
    return img


def seamless_band(n, seed="sband"):
    """A brass strip that runs on without a break: a bright top edge, a dark lower edge, studs along the middle."""
    img = Image.new("RGBA", (n, n))
    r = rng(seed)
    px = img.load()
    for y in range(n):
        for x in range(n):
            lit = 1.4 if y < 3 else 1.15 if y < 6 else 0.62 if y >= n - 3 else 0.82 if y >= n - 6 else 1.0
            c = shade(BRASS, lit)
            px[x, y] = tuple(max(0, min(255, v + r.randint(-5, 5))) for v in c) + (255,)
    for x in (3, 11, 19, 27):
        for dx, dy, f in ((0, 0, 1.6), (1, 0, 1.2), (0, 1, 0.9), (1, 1, 0.45)):
            px[x + dx, n // 2 - 1 + dy] = shade(BRASS, f) + (255,)
    return img


def seamless_vent(n, seed="svent"):
    """Slats that run across tile edges, each with a bright lower lip."""
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), shade(METAL, 0.9), grain=4, seed=seed)
    px = img.load()
    for y in range(n):
        for x in range(n):
            if y % 8 in (1, 2, 3, 4):
                px[x, y] = (6, 7, 10, 255)
            elif y % 8 == 5:
                px[x, y] = shade(METAL, 1.9) + (255,)
    return img


def seamless_truss(n, seed="struss"):
    """A lattice with two crossings a block, lines meeting at the tile edges so neighbors join into one diamond pattern."""
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), (20, 21, 27), grain=2, seed=seed)
    d = ImageDraw.Draw(img)
    line = (112, 118, 132, 255)
    half = n // 2
    for ox in (0, half):
        for oy in (0, half):
            d.line((ox, oy, ox + half - 1, oy + half - 1), fill=line)
            d.line((ox + half - 1, oy, ox, oy + half - 1), fill=line)
            d.line((ox + 1, oy, ox + half - 1, oy + half - 2), fill=line)
            d.line((ox + half - 2, oy, ox, oy + half - 2), fill=line)
    return img


def seamless_trim(n, seed="strim"):
    img = Image.new("RGBA", (n, n))
    fill(img, (0, 0, n, n), shade(METAL, 0.95), grain=4, seed=seed)
    px = img.load()
    for x in range(n):
        px[x, 0] = shade(METAL, 1.7) + (255,)
        px[x, n - 1] = shade(METAL, 0.4) + (255,)
    return img


def make_atlas():
    """The formed machines' materials, 32 x 32 each, 4 across and 5 down. The index of each is a constant in Quads.java.

    Every one is seamless: it meets itself on all four sides, so a wall made of them has no seams or brackets of its own. The pack
    tiles for the plate, the pillar and the coil are put over these by import_pack.py."""
    n = 32
    tiles = [
        panel(n, "t_plate"), seamless_vent(n), seamless_trim(n), seamless_band(n), ribs(n, COPPER, False, "t_ribs"), panel(n, "t_foot", shade(TRIM, 0.85)),
        clear_glass(n), glow(n, CYAN, "t_cyan"), glow(n, VIOLET, "t_violet"), Image.new("RGBA", (n, n), DARK + (255,)), console(n),
        pipe(n), seamless_truss(n), panel(n, "t_pillar", shade(METAL, 0.85)), panel(n, "t_cap", shade(METAL, 1.15)), glow(n, AMBER, "t_amber"),
        console(n, "t_console2"), pipe(n, "t_port2"), ribs(n, COPPER, True, "t_ribs_h"),
    ]
    img = Image.new("RGBA", (128, 160))
    for i, tile in enumerate(tiles):
        img.paste(tile, ((i % 4) * n, (i // 4) * n))
    save(img, "textures", "entity", "structure.png")


def cube(texture, particle=None):
    return {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD}:block/{texture}"}}


def column(top, side, bottom=None, front=None):
    return {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": f"{MOD}:block/{top}", "bottom": f"{MOD}:block/{bottom or top}", "side": f"{MOD}:block/{side}"}}


def box(frm, to, tex, faces=None):
    el = {"from": frm, "to": to, "faces": {}}
    for face in ("north", "south", "east", "west", "up", "down"):
        el["faces"][face] = {"texture": "#" + tex, "uv": (faces or {}).get(face, [0, 0, 16, 16])}
    return el


def elements_model(parts, textures, extra=None):
    out = {"parent": "minecraft:block/block", "textures": textures, "elements": parts}
    if extra:
        out.update(extra)
    return out


def pylon_models():
    t = {"p": f"{MOD}:block/pylon_base", "m": f"{MOD}:block/pylon_mast", "c": f"{MOD}:block/pylon_crown", "particle": f"{MOD}:block/pylon_base"}
    base = [box([0, 0, 0], [16, 4, 16], "p"), box([2, 4, 2], [14, 8, 14], "p"), box([5, 8, 5], [11, 16, 11], "m")]
    mast = [box([2, 0, 2], [14, 2, 14], "m"), box([5, 2, 5], [11, 14, 11], "m"), box([2, 14, 2], [14, 16, 14], "m")]
    crown = [box([3, 0, 3], [13, 3, 13], "m"), box([5, 3, 5], [11, 10, 11], "c"), box([4, 10, 4], [12, 12, 12], "c"),
             box([7, 12, 7], [9, 16, 9], "m")]
    return {"pylon_base": elements_model(base, t), "pylon_mast": elements_model(mast, t), "pylon_crown": elements_model(crown, t)}


def pack_machine_model(kind):
    face = lambda n: f"{MOD}:block/{kind}_{n}"
    return {"parent": "minecraft:block/cube", "textures": {"north": face("front"), "south": face("side"), "east": face("side2"), "west": face("side"),
            "up": face("top"), "down": face("side"), "particle": face("side")}}


def machine_model(kind):
    t = {"side": f"{MOD}:block/{kind}_side", "front": f"{MOD}:block/{kind}_front", "top": f"{MOD}:block/{kind}_top", "particle": f"{MOD}:block/{kind}_side"}
    parts = [box([0, 0, 0], [16, 2, 16], "side"), box([1, 2, 1], [15, 13, 15], "side"),
             box([0, 13, 0], [16, 16, 16], "top", {"north": [0, 0, 16, 3], "south": [0, 0, 16, 3], "east": [0, 0, 16, 3], "west": [0, 0, 16, 3]})]
    parts[1]["faces"]["south"]["texture"] = "#front"
    return elements_model(parts, t)


def main():
    # block textures
    ores = {
        "astrite_ore": ((78, 78, 84), CYAN), "resonite_ore": ((78, 78, 84), VIOLET),
        "voltite_ore": ((78, 78, 84), GREEN), "heliox_ore": ((78, 78, 84), AMBER),
    }
    for name, (base, color) in ores.items():
        save(ore(base, color, name), "textures", "block", name + ".png")
    save(panel(16, "casing"), "textures", "block", "reactor_casing.png")
    save(glass(16), "textures", "block", "arc_glass.png")
    save(coil_block(), "textures", "block", "coil_core.png")
    save(frame_block(), "textures", "block", "stabilizer_frame.png")
    save(bus_block(), "textures", "block", "matrix_bus.png")
    for kind in ("pulverizer", "refiner"):
        save(machine_side(16, kind + "s", COPPER if kind == "pulverizer" else VIOLET), "textures", "block", f"{kind}_side.png")
        save(machine_front(kind), "textures", "block", f"{kind}_front.png")
        save(machine_top(kind), "textures", "block", f"{kind}_top.png")
    save(controller_front("reactor"), "textures", "block", "reactor_controller.png")
    save(controller_front("capacitor"), "textures", "block", "capacitor_controller.png")
    for kind in ("base", "mast", "crown"):
        save(pylon_part(kind), "textures", "block", f"pylon_{kind}.png")
    make_atlas()

    dust(CYAN, "astrite_dust")
    dust(VIOLET, "resonite_dust")
    crystal(GREEN, "voltite_crystal")
    crystal(AMBER, "heliox_prism", prism=True)
    rod()
    slag()
    linker_tool()
    book()

    # block models
    models = {}
    for name in ("astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore", "reactor_casing", "arc_glass", "coil_core", "stabilizer_frame",
                 "matrix_bus", "reactor_controller", "capacitor_controller"):
        models[name] = cube(name)
    models["coil_core"] = {"parent": "minecraft:block/cube_column", "textures": {"end": f"{MOD}:block/coil_core_top", "side": f"{MOD}:block/coil_core"}}
    models["matrix_bus"] = {"parent": "minecraft:block/cube_column", "textures": {"end": f"{MOD}:block/matrix_bus_top", "side": f"{MOD}:block/matrix_bus"}}
    models["arc_glass"]["render_type"] = "minecraft:translucent"
    models["arc_pulverizer"] = pack_machine_model("pulverizer")
    models["resonance_refiner"] = pack_machine_model("refiner")
    models.update(pylon_models())
    for name, model in models.items():
        write(model, "models", "block", name + ".json", base=ASSETS)

    formed_blocks = {"reactor_casing", "arc_glass", "coil_core", "stabilizer_frame", "matrix_bus", "reactor_controller",
                     "capacitor_controller", "pylon_base", "pylon_mast", "pylon_crown"}
    for name in models:
        if name in formed_blocks:
            state = {"variants": {"formed=false": {"model": f"{MOD}:block/{name}"}, "formed=true": {"model": f"{MOD}:block/{name}"}}}
        else:
            state = {"variants": {"": {"model": f"{MOD}:block/{name}"}}}
        write(state, "blockstates", name + ".json", base=ASSETS)
        write({"model": {"type": "minecraft:model", "model": f"{MOD}:block/{name}"}}, "items", name + ".json", base=ASSETS)

    for item in ("astrite_dust", "resonite_dust", "charged_arc_fuel_rod", "voltite_crystal", "heliox_prism", "depleted_resonance_slag",
                 "pylon_linker", "guide_book"):
        write({"parent": "minecraft:item/handheld" if item == "pylon_linker" else "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{item}"}}, "models", "item", item + ".json", base=ASSETS)
        write({"model": {"type": "minecraft:model", "model": f"{MOD}:item/{item}"}}, "items", item + ".json", base=ASSETS)


if __name__ == "__main__":
    main()
