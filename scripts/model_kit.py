"""Arc Energy 3D model builder and painted atlas baker (PPU=4, deterministic)."""
import math
import random

from PIL import Image, ImageDraw

PPU = 4  # texture pixels per model unit
FACES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}

# base color, grain, edge style ("bevel", "soft" or None), rivets
MATERIALS = {
    "metal": ((58, 61, 70), 5, "bevel", True),
    "trim": ((104, 109, 122), 5, "bevel", True),
    "steel": ((142, 148, 160), 6, "bevel", False),
    "flat": ((54, 57, 66), 4, None, False),
    "dark": ((36, 38, 46), 3, "bevel", False),
    "black": ((18, 20, 26), 2, "soft", False),
    "bronze": ((86, 66, 56), 6, "bevel", True),
    "copper": ((198, 110, 64), 8, "bevel", False),
    "brass": ((212, 168, 60), 7, "bevel", False),
    "gold": ((226, 176, 58), 8, "bevel", False),
    "hazard": ((232, 184, 56), 5, "bevel", False),
    "vent": ((62, 65, 74), 4, "bevel", False),
    "cyan": ((46, 196, 214), 8, "soft", False),
    "cyan_bright": ((185, 246, 255), 5, "soft", False),
    "violet": ((156, 82, 226), 9, "soft", False),
    "violet_bright": ((218, 164, 255), 5, "soft", False),
    "amber": ((240, 170, 50), 8, "soft", False),
    "emerald": ((64, 212, 114), 8, "soft", False),
    "green": ((70, 210, 110), 7, "soft", False),
    "lamp": ((255, 96, 70), 8, "soft", False),
    "red": ((250, 62, 96), 9, "soft", False),
    "ember": ((255, 126, 32), 14, "soft", False),
    "white": ((230, 236, 246), 4, "soft", False),
    "glass": ((175, 228, 245), 0, None, False),
    "off": ((44, 56, 66), 3, "soft", False),
}


def box(start, end, material="metal", glows=False, rotate=None):
    return {"from": start, "to": end, "material": material, "glows": glows, "rotate": rotate}


def shade(color, amount):
    return tuple(max(0, min(255, int(c + amount))) for c in color[:3])


def patch(material, width, height, rng):
    base, grain, edge, rivets = MATERIALS[material]
    image = Image.new("RGBA", (width, height))
    for y in range(height):
        for x in range(width):
            image.putpixel((x, y), shade(base, rng.randint(-grain, grain)) + (255,))
    d = ImageDraw.Draw(image)
    if material == "glass":
        d.rectangle([0, 0, width - 1, height - 1], fill=base + (42,), outline=base + (195,))
        if min(width, height) >= 6:
            for offset in (width // 5, width // 5 + 3):
                d.line([offset, height - 2, offset + height, 1], fill=(255, 255, 255, 125))
        return image
    if material == "hazard":
        for y in range(height):
            for x in range(width):
                if (x + y) // 5 % 2:
                    image.putpixel((x, y), shade((30, 30, 34), rng.randint(-3, 3)) + (255,))
    if material == "vent" and width >= 8 and height >= 6:
        if width >= height:
            for y in range(2, height - 2, 4):
                d.rectangle([2, y, width - 3, y + 1], fill=(14, 15, 20, 255))
                if y + 2 < height - 1:
                    d.line([2, y + 2, width - 3, y + 2], fill=shade(base, 36) + (255,))
        else:
            for x in range(2, width - 2, 4):
                d.rectangle([x, 2, x + 1, height - 3], fill=(14, 15, 20, 255))
                if x + 2 < width - 1:
                    d.line([x + 2, 2, x + 2, height - 3], fill=shade(base, 36) + (255,))
    if material in ("cyan", "violet", "amber", "emerald", "green", "lamp", "red") and min(width, height) >= 4:
        inset = max(1, min(width, height) // 4)
        d.rectangle([inset, inset, width - 1 - inset, height - 1 - inset], fill=shade(base, 65) + (255,))
    if material in ("copper", "brass") and min(width, height) >= 6:
        d.line([1, height // 2, width - 2, height // 2], fill=shade(base, 32) + (255,))
    if edge and width > 2 and height > 2:
        strength = 1.0 if edge == "bevel" else 0.5
        d.line([1, 1, width - 2, 1], fill=shade(base, 38 * strength) + (255,))
        d.line([1, 1, 1, height - 2], fill=shade(base, 24 * strength) + (255,))
        d.line([1, height - 2, width - 2, height - 2], fill=shade(base, -26 * strength) + (255,))
        d.line([width - 2, 1, width - 2, height - 2], fill=shade(base, -18 * strength) + (255,))
        d.rectangle([0, 0, width - 1, height - 1], outline=shade(base, -44 * strength) + (255,))
    if rivets and width >= 16 and height >= 16:
        for x in (4, width - 6):
            for y in (4, height - 6):
                d.rectangle([x, y, x + 1, y + 1], fill=shade(base, -34) + (255,))
                d.point((x, y), fill=shade(base, 58) + (255,))
    for _ in range(width * height // 180 if material in ("metal", "trim", "bronze", "flat") else 0):
        x, y = rng.randint(2, max(2, width - 3)), rng.randint(2, max(2, height - 3))
        if x < width and y < height:
            stain = (16, 4, -8) if material == "bronze" or rng.random() < 0.35 else (18, 18, 18)
            image.putpixel((x, y), tuple(max(0, min(255, c + s)) for c, s in zip(base, stain)) + (255,))
    return image


def face_size(element, face):
    a, b = FACES[face]
    return tuple(max(1, int(math.ceil((element["to"][i] - element["from"][i]) * PPU - 1e-6))) for i in (a, b))


def bake(models):
    """Paints one atlas for all the given element lists. Returns (atlas, model_elements_dict)."""
    keys = sorted({(e["material"], *face_size(e, f)) for elements in models.values() for e in elements for f in FACES},
                  key=lambda k: (-k[2], -k[1], k[0]))
    size = 64
    while True:
        spots, x, y, row = {}, 0, 0, 0
        for key in keys:
            _, w, h = key
            if x + w > size:
                x, y, row = 0, y + row, 0
            spots[key] = (x, y)
            x, row = x + w, max(row, h)
        if y + row <= size and max(k[1] for k in keys) <= size:
            break
        size *= 2
    atlas = Image.new("RGBA", (size, size))
    for key, spot in spots.items():
        material, w, h = key
        atlas.paste(patch(material, w, h, random.Random(f"{material}{w}x{h}")), spot)
    unit = 16 / size
    result = {}
    for name, elements in models.items():
        out = []
        for e in elements:
            faces = {}
            for f in FACES:
                w, h = face_size(e, f)
                x, y = spots[(e["material"], w, h)]
                faces[f] = {"uv": [x * unit, y * unit, (x + w) * unit, (y + h) * unit], "texture": "#atlas"}
            element = {"from": [round(v, 3) for v in e["from"]], "to": [round(v, 3) for v in e["to"]], "faces": faces}
            if e["glows"]:
                element["light_emission"] = 15
            if e["rotate"]:
                element["rotation"] = e["rotate"]
            out.append(element)
        result[name] = out
    return atlas, result


def octagon(z0, z1, radius, material, glows=False):
    """Two crossed slabs forming an octagonal collar around the Z axis, inset 0.02 to prevent z-fighting."""
    cut = radius * 0.3
    return [box([8 - radius, 8 - radius + cut, z0], [8 + radius, 8 + radius - cut, z1], material, glows),
            box([8 - radius + cut, 8 - radius, z0 + 0.02], [8 + radius - cut, 8 + radius, z1 - 0.02], material, glows)]


def ring(y0, y1, radius, material, glows=False):
    """Two crossed slabs forming an octagonal collar around the Y axis, inset 0.02 to prevent z-fighting."""
    cut = radius * 0.3
    return [box([8 - radius, y0, 8 - radius + cut], [8 + radius, y1, 8 + radius - cut], material, glows),
            box([8 - radius + cut, y0 + 0.02, 8 - radius], [8 + radius - cut, y1 - 0.02, 8 + radius], material, glows)]
