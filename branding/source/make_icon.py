"""The logo: the Pylon Crown block rendered large from its own model and set on the studio's night tile.

Run from the repository root: python branding/source/make_icon.py
Writes branding/icon/pylon_crown.png, icon_<size>.png, arc_energy_logo.png, and common/src/main/resources/arc_energy_logo.png.
"""
import base64
import json
import math
from pathlib import Path

from PIL import Image, ImageChops, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "version-26.3/src/main/resources/assets/arc_energy"
OUT = ROOT / "branding/icon"
COMMON_RES = ROOT / "common/src/main/resources"

# Corners of each face as (top left, top right, bottom left), picking the low (0) or high (1) end of x, y, z.
FACES = {
    "north": ((1, 1, 0), (0, 1, 0), (1, 0, 0)),
    "south": ((0, 1, 1), (1, 1, 1), (0, 0, 1)),
    "west": ((0, 1, 0), (0, 1, 1), (0, 0, 0)),
    "east": ((1, 1, 1), (1, 1, 0), (1, 0, 1)),
    "up": ((0, 1, 0), (1, 1, 0), (0, 1, 1)),
    "down": ((0, 0, 1), (1, 0, 1), (0, 0, 0)),
}
LIGHT = (-0.35, 0.75, 0.56)


def turn(point, axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    p = list(point)
    i, j = [(1, 2), (2, 0), (0, 1)][axis]
    p[i], p[j] = c * point[i] - s * point[j], s * point[i] + c * point[j]
    return p


def resolve_texture(textures: dict, ref: str) -> Path:
    seen = set()
    cur = ref
    while cur.startswith("#"):
        key = cur[1:]
        if key in seen or key not in textures:
            raise KeyError(f"Unresolved texture reference: {ref}")
        seen.add(key)
        cur = textures[key]
    if ":" in cur:
        _, cur = cur.split(":", 1)
    return ASSETS / "textures" / f"{cur}.png"


def render(size: int, model_rel: str = "models/block/pylon_crown.json", turned=(28, 225, 0)) -> Image.Image:
    model = json.loads((ASSETS / model_rel).read_text(encoding="utf-8"))
    textures = model.get("textures", {})
    atlas_cache: dict[str, tuple[Image.Image, object]] = {}

    def get_atlas(ref: str):
        if ref not in atlas_cache:
            path = resolve_texture(textures, ref)
            img = Image.open(path).convert("RGBA")
            atlas_cache[ref] = (img, img.load())
        return atlas_cache[ref]

    rx, ry, rz = turned

    def view(p):
        return turn(turn(turn(p, 2, rz), 1, ry), 0, rx)

    quads = []
    for element in model["elements"]:
        ends = (element["from"], element["to"])
        own = element.get("rotation")
        for name, face in element["faces"].items():
            tex_ref = face.get("texture", "#atlas")
            points = []
            for corner in FACES[name]:
                p = [ends[corner[k]][k] for k in range(3)]
                if own:
                    o = own["origin"]
                    p = turn([p[k] - o[k] for k in range(3)], "xyz".index(own["axis"]), own["angle"])
                    p = [p[k] + o[k] for k in range(3)]
                points.append(view([v - 8 for v in p]))
            tl, tr, bl = points
            across = [tr[k] - tl[k] for k in range(3)]
            down = [bl[k] - tl[k] for k in range(3)]
            normal = [
                down[1] * across[2] - down[2] * across[1],
                down[2] * across[0] - down[0] * across[2],
                down[0] * across[1] - down[1] * across[0],
            ]
            length = math.sqrt(sum(v * v for v in normal)) or 1.0
            normal = [v / length for v in normal]
            if normal[2] > 1e-6:
                shade = 0.62 + 0.45 * max(0.0, sum(normal[k] * LIGHT[k] for k in range(3)))
                quads.append((tl, across, down, face["uv"], shade, tex_ref, face.get("rotation", 0)))

    corners = [
        (tl[0] + a * across[0] + b * down[0], tl[1] + a * across[1] + b * down[1])
        for tl, across, down, _, _, _, _ in quads
        for a in (0, 1)
        for b in (0, 1)
    ]
    xs, ys = [c[0] for c in corners], [c[1] for c in corners]
    scale = size / max(max(xs) - min(xs), max(ys) - min(ys))
    left = size / 2 - scale * (max(xs) + min(xs)) / 2
    top = size / 2 + scale * (max(ys) + min(ys)) / 2

    image = Image.new("RGBA", (size, size))
    out = image.load()
    depth = [[-1e9] * size for _ in range(size)]
    glass = []

    for tl, across, down, uv, shade, tex_ref, uv_rot in quads:
        atlas, texels = get_atlas(tex_ref)
        ox, oy = left + scale * tl[0], top - scale * tl[1]
        ax, ay, bx, by = scale * across[0], -scale * across[1], scale * down[0], -scale * down[1]
        det = ax * by - ay * bx
        if abs(det) < 1e-9:
            continue
        px = [ox, ox + ax, ox + bx, ox + ax + bx]
        py = [oy, oy + ay, oy + by, oy + ay + by]
        for y in range(max(0, int(min(py))), min(size, int(max(py)) + 2)):
            for x in range(max(0, int(min(px))), min(size, int(max(px)) + 2)):
                dx, dy = x + 0.5 - ox, y + 0.5 - oy
                a = (dx * by - dy * bx) / det
                b = (dy * ax - dx * ay) / det
                if not (-0.001 <= a <= 1.001 and -0.001 <= b <= 1.001):
                    continue
                z = tl[2] + a * across[2] + b * down[2]
                if z <= depth[y][x]:
                    continue
                ua = min(max(a, 0.001), 0.999)
                vb = min(max(b, 0.001), 0.999)
                if uv_rot == 90:
                    ua, vb = vb, 1.0 - ua
                elif uv_rot == 180:
                    ua, vb = 1.0 - ua, 1.0 - vb
                elif uv_rot == 270:
                    ua, vb = 1.0 - vb, ua
                u = (uv[0] + (uv[2] - uv[0]) * ua) / 16 * atlas.width
                v = (uv[1] + (uv[3] - uv[1]) * vb) / 16 * atlas.height
                r, g, bl_, alpha = texels[
                    min(atlas.width - 1, max(0, int(u))),
                    min(atlas.height - 1, max(0, int(v))),
                ]
                color = (min(255, int(r * shade)), min(255, int(g * shade)), min(255, int(bl_ * shade)))
                if alpha == 255:
                    depth[y][x] = z
                    out[x, y] = color + (255,)
                elif alpha:
                    glass.append((z, x, y, color, alpha / 255))

    for z, x, y, color, share in sorted(glass):
        if z > depth[y][x]:
            under = out[x, y]
            out[x, y] = tuple(int(color[k] * share + under[k] * (1 - share)) for k in range(3)) + (
                int(255 * share + under[3] * (1 - share)),
            )
    return image


def tile(size: int) -> Image.Image:
    """The studio's night tile with stepped corners and a cyan glow."""
    n = 32
    small = Image.new("RGBA", (n, n))
    for y in range(n):
        for x in range(n):
            cx, cy = min(max(x, 3.5), n - 4.5), min(max(y, 3.5), n - 4.5)
            if math.hypot(x - cx, y - cy) > 4:
                continue
            glow = max(0.0, 1.0 - math.hypot(x - 22, y - 9) / 17)
            small.putpixel((x, y), tuple(int(a + (b - a) * glow) for a, b in zip((24, 22, 38), (34, 74, 104))) + (255,))
    edge = small.copy()
    for y in range(n):
        for x in range(n):
            if small.getpixel((x, y))[3] and any(
                not (0 <= x + dx < n and 0 <= y + dy < n) or not small.getpixel((x + dx, y + dy))[3]
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
            ):
                edge.putpixel((x, y), (58, 54, 88, 255) if y < n // 2 else (46, 42, 70, 255))
    return edge.resize((size, size), Image.NEAREST)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    COMMON_RES.mkdir(parents=True, exist_ok=True)

    crown = render(1024, "models/block/pylon_crown.json", turned=(28, 225, 0))
    crown = crown.crop(crown.getbbox())
    square = Image.new("RGBA", (max(crown.size),) * 2)
    square.paste(crown, ((square.width - crown.width) // 2, (square.height - crown.height) // 2))
    square.save(OUT / "pylon_crown.png", optimize=True)

    infuser = render(512, "models/block/arc_infuser_lit.json", turned=(28, 225, 0))
    infuser = infuser.crop(infuser.getbbox())
    inf_sq = Image.new("RGBA", (max(infuser.size),) * 2)
    inf_sq.paste(infuser, ((inf_sq.width - infuser.width) // 2, (inf_sq.height - infuser.height) // 2))
    inf_sq.save(OUT / "arc_infuser.png", optimize=True)

    icon = tile(1024)
    art = crown.copy()
    art.thumbnail((840, 840), Image.LANCZOS)
    at = ((1024 - art.width) // 2, (1024 - art.height) // 2)
    mask = Image.new("L", (1024, 1024))
    mask.paste(art.getchannel("A"), at)
    rim = mask.filter(ImageFilter.MaxFilter(17))
    icon.paste(Image.new("RGBA", icon.size, (8, 7, 14, 255)), (0, 0), ImageChops.multiply(rim, icon.getchannel("A")))
    icon.alpha_composite(art, at)

    for size in (32, 64, 128, 256, 512, 1024):
        icon.resize((size, size), Image.LANCZOS).save(OUT / f"icon_{size}.png", optimize=True)
    for path in (OUT / "arc_energy_logo.png", COMMON_RES / "arc_energy_logo.png"):
        icon.resize((512, 512), Image.LANCZOS).save(path, optimize=True)
    b64 = base64.b64encode((OUT / "icon_512.png").read_bytes()).decode("ascii")
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512">\n'
        f'  <image width="512" height="512" href="data:image/png;base64,{b64}"/>\n'
        '</svg>\n'
    )
    (OUT / "icon.svg").write_text(svg, encoding="utf-8")
    print("wrote", OUT)


if __name__ == "__main__":
    main()
