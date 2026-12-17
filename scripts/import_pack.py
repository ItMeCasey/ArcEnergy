"""Cuts the block faces and item icons out of the Arc Energy asset pack and writes them as the mod's textures.

Run after make_assets.py: python scripts/import_pack.py <unzipped pack folder>
The sheets are found by what they hold, not by their file names (the pack's names are out of order). Boxes are in sheet pixels
(2720 x 1530). Each crop is shrunk with a box filter to 32 x 32. Nothing from the pack is committed except these outputs.
"""
import os
import sys

import numpy as np
from PIL import Image, ImageEnhance
from scipy import ndimage

PACK = sys.argv[1]
ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "version-26.3", "src", "main", "resources", "assets", "arc_energy")
SIZE = 32

SHEETS = {
    "ores": "02_texture_sheets/arc_energy_multiblock_parts_sheet.png",
    "items": "02_texture_sheets/arc_energy_ores_and_crystals_sheet.png",
    "parts": "02_texture_sheets/arc_energy_pylon_parts_sheet.png",
    "machines": "03_items_and_emissives/arc_energy_items_4x3_sheet.png",
}
_cache = {}


def sheet(name):
    if name not in _cache:
        _cache[name] = Image.open(os.path.join(PACK, SHEETS[name])).convert("RGBA")
    return _cache[name]


def cell(cx, cy, box):
    """A box read off the 680-wide contact sheet, in sheet pixels."""
    return tuple(int(v * 4) for v in (box[0] - cx, box[1] - cy, box[2] - cx, box[3] - cy))


def scaled(box, f=1.056):
    """A box read off the 2576-wide view of a sheet."""
    return tuple(int(v * f) for v in box)


def tile(name, box, size=SIZE, inset=0.045):
    """A block face: the box shrunk a little so the sheet's border and background stay out, then made fully opaque."""
    x0, y0, x1, y1 = box
    dx, dy = (x1 - x0) * inset, (y1 - y0) * inset
    img = sheet(name).crop((int(x0 + dx), int(y0 + dy), int(x1 - dx), int(y1 - dy))).resize((size, size), Image.BOX).convert("RGBA")
    img.putalpha(255)
    return img


def icon(box, size=SIZE):
    """An item icon: cropped to what is drawn, centered on a square, shrunk."""
    im = sheet("items").crop(box)
    bbox = im.getchannel("A").point(lambda v: 255 if v > 40 else 0).getbbox()
    im = im.crop(bbox)
    side = max(im.size)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(im, ((side - im.size[0]) // 2, (side - im.size[1]) // 2))
    # nearest, not a filter: the pack's pixels are big, so one sample per output pixel keeps them hard
    small = square.resize((size, size), Image.NEAREST)
    alpha = small.getchannel("A").point(lambda v: 255 if v > 127 else 0)
    small.putalpha(alpha)
    return small


def save(img, *path):
    full = os.path.join(ASSETS, "textures", *path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


def mirrored(casing):
    """The middle 16 x 16 of a face, mirrored into 32 x 32: it joins itself on all four sides."""
    mid = casing.crop((8, 8, 24, 24))
    out = Image.new("RGBA", (SIZE, SIZE))
    out.paste(mid, (0, 0))
    out.paste(mid.transpose(Image.FLIP_LEFT_RIGHT), (16, 0))
    out.paste(mid.transpose(Image.FLIP_TOP_BOTTOM), (0, 16))
    out.paste(mid.transpose(Image.ROTATE_180), (16, 16))
    return out


def brushed_plate(casing):
    """A calm plate in the casing's own color: fine grain and faint horizontal brushing, wrapped so it meets itself on every side."""
    mid = np.array(casing.crop((8, 8, 24, 24)).convert("RGB"), dtype=float)
    base = mid.reshape(-1, 3).mean(axis=0)
    rnd = np.random.default_rng(7)
    grain = rnd.normal(0, 4.0, (SIZE, SIZE, 1))
    # brushing: noise smoothed along x only, wrapped
    streak = rnd.normal(0, 5.0, (SIZE, SIZE, 1))
    streak = (streak + np.roll(streak, 1, axis=1) + np.roll(streak, 2, axis=1) + np.roll(streak, -1, axis=1)) / 3
    base = base * 1.35
    arr = np.clip(base + grain + streak, 0, 255).astype("uint8")
    img = Image.fromarray(arr, "RGB").convert("RGBA")
    return img


COPPER = (196, 112, 64)


def coil_winding():
    """A clean winding: eight turns a block, each a highlight, a body and a shadow line, with a thin dark gap between turns."""
    img = Image.new("RGBA", (SIZE, SIZE))
    px = img.load()
    pattern = [1.35, 1.15, 1.0, 1.0, 0.8, 0.55, 0.35, 0.3]
    for y in range(SIZE):
        f = pattern[y % 4 * 2] if False else [1.3, 1.05, 0.8, 0.3][y % 4]
        for x in range(SIZE):
            shade_x = 1.0 + (0.06 if (x // 4) % 2 == 0 else -0.04)
            px[x, y] = tuple(max(0, min(255, int(c * f * shade_x))) for c in COPPER) + (255,)
    return img


def console_on(plate, violet):
    """A control panel on the plate: a dark screen with lit rows, three lamps and a row of keys. The plate runs on around it."""
    img = plate.copy()
    px = img.load()
    accent = (150, 80, 220) if violet else (46, 196, 214)
    lamp2 = (240, 170, 50) if violet else (150, 80, 220)
    for y in range(6, 17):
        for x in range(5, 27):
            edge = y in (6, 16) or x in (5, 26)
            px[x, y] = (60, 64, 72, 255) if edge else (10, 12, 16, 255)
    for row, y in enumerate((8, 10, 12, 14)):
        for x in range(7, 7 + (20 if row % 2 == 0 else 13)):
            px[x, y] = accent + (255,)
    for i, c in enumerate((accent, lamp2, (70, 210, 110))):
        for dx in range(3):
            for dy in range(2):
                px[7 + i * 5 + dx, 19 + dy] = c + (255,)
    for i in range(6):
        for dx in range(3):
            for dy in range(3):
                px[6 + i * 4 + dx, 24 + dy] = (90, 96, 108, 255) if dy < 2 else (40, 44, 52, 255)
    return img


def port_on(plate, violet):
    """A power port on the plate: a square frame, a dark well and a glowing core."""
    img = plate.copy()
    px = img.load()
    glow = (150, 80, 220) if violet else (46, 196, 214)
    for y in range(6, 26):
        for x in range(6, 26):
            edge = min(x - 6, 25 - x, y - 6, 25 - y)
            if edge == 0:
                px[x, y] = (30, 32, 38, 255)
            elif edge in (1, 2):
                px[x, y] = (96, 102, 114, 255) if edge == 1 else (60, 64, 72, 255)
            elif edge < 6:
                px[x, y] = (10, 12, 16, 255)
            else:
                px[x, y] = tuple(min(255, int(c * (1.3 if edge > 7 else 1.0))) for c in glow) + (255,)
    return img


def seamless(casing):
    """The casing tile with its gold corner brackets painted out, so plates meet edge to edge as one wall."""
    img = casing.copy()
    px = img.load()
    for cx in (0, SIZE - 9):
        for cy in (0, SIZE - 9):
            for dx in range(9):
                for dy in range(9):
                    px[cx + dx, cy + dy] = px[SIZE // 2 - 4 + dx % 8, SIZE // 2 - 4 + dy % 8]
    return img


def tint(img, f):
    return ImageEnhance.Brightness(img).enhance(f)


CASING_SHEET = None


def casing_tiles():
    """The twelve full-block casing tiles Casey drew (a 5 + 4 + 4 grid), cut out whole: their edge details are meant to meet."""
    sheet = Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "docs", "reference", "casing_tiles_source.png")).convert("RGBA")
    f = 1.056
    cols = [(80, 444), (593, 957), (1104, 1472), (1618, 1983), (2130, 2496)]
    rows = [(80, 443), (543, 909), (1005, 1369)]
    names = {(0, 0): "plate_bottom", (0, 1): "band", (0, 2): "vent_half", (0, 3): "pillar", (0, 4): "truss",
             (1, 0): "cross", (1, 1): "vent_square", (1, 2): "octagon", (1, 3): "octagon_gold",
             (2, 0): "plain", (2, 1): "band_cross", (2, 2): "vent_big", (2, 3): "pipe"}
    out = {}
    for (r, c), name in names.items():
        x0, x1 = cols[c]
        y0, y1 = rows[r]
        box = (int((x0 + 2) * f), int((y0 + 2) * f), int((x1 - 2) * f), int((y1 - 2) * f))
        img = sheet.crop(box).resize((SIZE, SIZE), Image.BOX).convert("RGBA")
        img.putalpha(255)
        out[name] = img
    return out


def main():
    # block faces
    m = lambda b, row: cell(680, 510, b)
    machines = {}
    for kind, y in (("pulverizer", 532), ("refiner", 659), ("controller", 785)):
        for face, x in (("front", 852), ("side", 977), ("top", 1102), ("side2", 1227)):
            machines[f"{kind}_{face}"] = tile("machines", cell(680, 510, (x, y, x + 86, y + 86)))
    for name, img in machines.items():
        if not name.startswith("controller"):
            save(img, "block", name + ".png")
    parts = {
        "bus": tile("parts", cell(680, 255, (977, 280, 1063, 362))),
        "casing": tile("parts", cell(680, 255, (1222, 280, 1308, 362))),
        "coil": tile("parts", cell(680, 255, (983, 410, 1058, 485))),
        "coil_raw": tile("parts", cell(680, 255, (977, 404, 1063, 490)), inset=0.0),
        "ring": tile("parts", cell(680, 255, (1102, 404, 1188, 490))),
        "port": tile("parts", cell(680, 255, (1102, 280, 1188, 362))),
    }
    save(parts["casing"], "block", "reactor_casing.png")
    save(parts["bus"], "block", "matrix_bus.png")
    save(parts["coil"], "block", "coil_core.png")
    save(parts["ring"], "block", "coil_core_top.png")
    save(tint(parts["casing"], 0.85), "block", "matrix_bus_top.png")
    save(parts["port"], "block", "pylon_base.png")
    save(parts["coil"], "block", "pylon_mast.png")
    save(parts["ring"], "block", "pylon_crown.png")
    save(parts["ring"], "block", "stabilizer_frame.png")
    glass = Image.new("RGBA", (SIZE, SIZE), (150, 215, 235, 14))
    corners = parts["casing"]
    for box in ((0, 0, 8, 8), (24, 0, 32, 8), (0, 24, 8, 32), (24, 24, 32, 32)):
        glass.paste(corners.crop(box), box[:2])
    # a one texel frame, solid, so the pane reads as glass even though it is clear
    edge = glass.load()
    for i in range(SIZE):
        for x, y, c in ((i, 0, (205, 235, 245)), (0, i, (205, 235, 245)), (i, SIZE - 1, (95, 140, 160)), (SIZE - 1, i, (95, 140, 160))):
            edge[x, y] = c + (255,)
    save(glass, "block", "arc_glass.png")
    save(machines["controller_front"], "block", "reactor_controller.png")
    # the capacitor is violet and amber where the reactor is cyan and brass: red and blue swapped
    swap = lambda im: Image.merge("RGBA", (im.getchannel("B"), im.getchannel("G"), im.getchannel("R"), im.getchannel("A")))
    save(swap(machines["controller_front"]), "block", "capacitor_controller.png")

    # ores: the dark variants, which every ore on the sheet has
    ores = {"astrite_ore": (1332, 45, 1627, 340), "resonite_ore": (1332, 400, 1627, 693),
            "voltite_ore": (950, 757, 1243, 1052), "heliox_ore": (950, 1115, 1243, 1410)}
    for name, box in ores.items():
        save(tile("ores", scaled(box)), "block", name + ".png")

    # items, found as the sheet's connected pictures
    a = np.array(sheet("items"))[:, :, 3]
    lab, n = ndimage.label(ndimage.binary_dilation(a > 40, iterations=12))
    found = [o for o in ndimage.find_objects(lab) if (o[0].stop - o[0].start) * (o[1].stop - o[1].start) > 8000]
    boxes = sorted(((o[1].start, o[0].start, o[1].stop, o[0].stop) for o in found), key=lambda b: (b[1] // 400, b[0]))
    names = ["raw_astrite", "raw_resonite", "astrite_dust", "resonite_dust", "voltite_crystal", "heliox_prism", "arc_alloy_ingot",
             "charged_arc_fuel_rod", "depleted_resonance_slag", "arc_coil", "arc_plate", "arc_lens"]
    for name, box in zip(names, boxes):
        img = icon(box)
        if name in ("astrite_dust", "resonite_dust", "voltite_crystal", "heliox_prism", "charged_arc_fuel_rod", "depleted_resonance_slag"):
            save(img, "item", name + ".png")
        if name == "arc_plate":
            plate = tile("items", box)
        if name == "arc_coil":
            coil_icon = img

    # the atlas the formed machines are drawn from: pack tiles for plates, ribs, pipes and the console
    atlas_path = os.path.join(ASSETS, "textures", "entity", "structure.png")
    atlas = Image.open(atlas_path).convert("RGBA")
    big = Image.new("RGBA", (128, 288))
    big.paste(atlas, (0, 0))
    atlas = big
    # materials made for the formed machine, in the pack's colors: each meets itself on every side, so nothing shows where tiles join
    plate_seamless = brushed_plate(parts["casing"])
    swap = lambda im: Image.merge("RGBA", (im.getchannel("B"), im.getchannel("G"), im.getchannel("R"), im.getchannel("A")))
    winding = coil_winding()
    put = {0: plate_seamless, 2: tint(plate_seamless, 1.0), 4: winding, 5: tint(plate_seamless, 0.7),
           10: console_on(plate_seamless, False), 11: port_on(plate_seamless, False), 13: tint(plate_seamless, 1.15), 14: tint(plate_seamless, 1.2),
           16: console_on(plate_seamless, True), 17: port_on(plate_seamless, True), 18: winding.rotate(90)}
    # the casing tiles go in the atlas after the materials: rows 5 and 6, then a third row
    casing = casing_tiles()
    order = ["plate_bottom", "band", "vent_half", "pillar", "truss", "cross", "vent_square", "octagon", "octagon_gold", "plain", "band_cross",
             "vent_big", "pipe"]
    for i, name in enumerate(order):
        put[20 + i] = casing[name]
    for index, img in put.items():
        atlas.paste(img, ((index % 4) * 32, (index // 4) * 32))
    atlas.save(atlas_path)
    print("wrote", len(names), "items, the block faces and the atlas")


main()
