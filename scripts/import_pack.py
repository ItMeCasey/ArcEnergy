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
    # the plain middle of the casing, mirrored on both axes, meets itself on every side: a wall of it has no per-block edges
    plate_seamless = mirrored(parts["casing"])
    swap = lambda im: Image.merge("RGBA", (im.getchannel("B"), im.getchannel("G"), im.getchannel("R"), im.getchannel("A")))
    winding = parts["coil_raw"].crop((3, 2, 13, 30)).resize((SIZE, SIZE), Image.NEAREST)
    put = {0: plate_seamless, 2: tint(plate_seamless, 0.62), 4: winding, 5: tint(plate_seamless, 0.7), 10: machines["controller_front"],
           11: parts["bus"], 13: tint(plate_seamless, 0.8), 14: tint(plate_seamless, 1.12),
           16: swap(machines["controller_front"]), 17: swap(parts["bus"]), 18: winding.rotate(90)}
    for index, img in put.items():
        atlas.paste(img, ((index % 4) * 32, (index // 4) * 32))
    atlas.save(atlas_path)
    print("wrote", len(names), "items, the block faces and the atlas")


main()
