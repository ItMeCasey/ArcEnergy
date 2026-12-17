"""Draws the agreed base shape of the reactor (docs/MULTIBLOCK_SHAPE.md) as an isometric view, a front view and a top-down view.

Run: python scripts/shape_views.py   (writes docs/reference/view_iso.png, view_front.png, view_topdown.png)
"""
import math
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "docs", "reference")
W_, D_, H_ = 5, 5, 9
G = (120, 124, 134)
PLATE = (96, 100, 112); BLUE = (120, 200, 255); ORANGE = (255, 150, 40); GREEN = (90, 220, 120); VENT = (190, 110, 230); COIL = (214, 128, 70)
PT = (86, 102, 180, 255); PL = (60, 72, 130, 255); PR = (44, 54, 100, 255); PE = (160, 176, 255, 255)
AMBER = (240, 170, 50)   # the window frame: amber on the reactor, cyan on the capacitor
CYAN = (46, 196, 214)
FRAME = 0.14             # how thick the frame is, drawn inside the glass area
SHAFT = 0.25      # half the width of the pillar between its two ends: the shaft is half a block thick
END = 0.5         # half the width of its bottom and top block: twice as wide, one block thick, centred on the corner


def kind(face, u, v):
    if face == "s" and v == 1 and u == 2:
        return ORANGE
    if face == "s" and v == 1 and u in (1, 3):
        return GREEN
    if v == 0 and u in (1, 2, 3):
        return VENT
    if 2 <= v <= 7 and u in (1, 2, 3):
        return BLUE
    return PLATE


CUT = 0.5   # how much of the outer corner of each corner coil piece is cut away, leaving a diagonal face


def coil_cells():
    """The eight coil pieces as outlines in plan (x, z): squares along the ring, and in each corner a square with its outer corner cut off."""
    cells = []
    for x in range(1, 4):
        for z in range(1, 4):
            if x == 2 and z == 2:
                continue
            pts = [(x, z), (x + 1, z), (x + 1, z + 1), (x, z + 1)]
            if (x, z) in ((1, 1), (3, 1), (1, 3), (3, 3)):
                cx = x if x == 1 else x + 1       # the outer corner of the cell
                cz = z if z == 1 else z + 1
                i = pts.index((cx, cz))
                prev, nxt = pts[i - 1], pts[(i + 1) % 4]
                def toward(a, b):
                    return (a[0] + (b[0] - a[0]) * CUT, a[1] + (b[1] - a[1]) * CUT)
                pts = pts[:i] + [toward((cx, cz), prev), toward((cx, cz), nxt)] + pts[i + 1:]
            cells.append(((x, z), pts))
    return cells


def roof_kind(x, z):
    return VENT if x in (0, 4) or z in (0, 4) or (x == 2 and z == 2) else PLATE


# ---- isometric
S = 60
ang = math.radians(30)


def P(x, y, z):
    return ((x - z) * math.cos(ang) * S + 560, (x + z) * math.sin(ang) * S - y * S + 590)


def iso(frame=AMBER, name="view_iso.png"):
    base = Image.new("RGBA", (1120, 1080), (24, 24, 28, 255))
    d = ImageDraw.Draw(base)

    def pillar(dr, cx, cz):
        # shaft, then the foot and the cap, each a block thick and twice as wide
        for (y0, y1, h) in ((1, H_ - 1, SHAFT), (0, 1, END), (H_ - 1, H_, END)):
            x0, x1, z0, z1 = cx - h, cx + h, cz - h, cz + h
            dr.polygon([P(x0, y1, z0), P(x1, y1, z0), P(x1, y1, z1), P(x0, y1, z1)], fill=PT, outline=PE)
            dr.polygon([P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1)], fill=PL, outline=PE)
            dr.polygon([P(x1, y0, z0), P(x1, y0, z1), P(x1, y1, z1), P(x1, y1, z0)], fill=PR, outline=PE)

    for cx, cz in [(0, 0), (5, 0), (0, 5)]:
        pillar(d, cx, cz)
    over = Image.new("RGBA", base.size, (0, 0, 0, 0))
    od = ImageDraw.Draw(over)

    def side(face, u, v):
        if face == "n":
            return [(u, v, 0), (u + 1, v, 0), (u + 1, v + 1, 0), (u, v + 1, 0)]
        if face == "s":
            return [(u, v, D_), (u + 1, v, D_), (u + 1, v + 1, D_), (u, v + 1, D_)]
        if face == "w":
            return [(0, v, u), (0, v, u + 1), (0, v + 1, u + 1), (0, v + 1, u)]
        return [(W_, v, u), (W_, v, u + 1), (W_, v + 1, u + 1), (W_, v + 1, u)]

    # only the faces turned toward the camera are drawn (south, east and the top): the others are culled, so nothing shows through
    for face in "se":
        for u in range(5):
            for v in range(H_):
                c = kind(face, u, v)
                od.polygon([P(*p) for p in side(face, u, v)], fill=c + (255,), outline=(160, 164, 176, 255))
    def rect(face, u0, v0, u1, v1):
        if face == "s":
            return [(u0, v0, D_), (u1, v0, D_), (u1, v1, D_), (u0, v1, D_)]
        return [(W_, v0, u0), (W_, v0, u1), (W_, v1, u1), (W_, v1, u0)]

    # the window frame sits inside the glass area: four thin bars along its edge, in front of the glass
    for face in "se":
        u0, u1, v0, v1 = 1, 4, 2, 8
        t = FRAME
        for (a, b, c, e) in ((u0, v0, u1, v0 + t), (u0, v1 - t, u1, v1), (u0, v0, u0 + t, v1), (u1 - t, v0, u1, v1)):
            od.polygon([P(*p) for p in rect(face, a, b, c, e)], fill=frame + (255,), outline=frame + (255,))
    for x in range(5):
        for z in range(5):
            od.polygon([P(x, H_, z), P(x + 1, H_, z), P(x + 1, H_, z + 1), P(x, H_, z + 1)], fill=roof_kind(x, z) + (255,), outline=(160, 164, 176, 255))
    out = Image.alpha_composite(base, over)
    cd = ImageDraw.Draw(out)
    TOP = COIL + (255,); EDGE = (250, 190, 130, 255)
    # back to front, so nearer pieces cover farther ones; a side face is drawn only when it turns toward the camera
    for (x, z), pts in sorted(coil_cells(), key=lambda c: c[0][0] + c[0][1]):
        y0, y1 = H_, H_ + 1
        n = len(pts)
        for i in range(n):
            (ax, az), (bx, bz) = pts[i], pts[(i + 1) % n]
            ex, ez = bx - ax, bz - az
            nx, nz = ez, -ex                       # outward normal of this edge (the polygon runs clockwise from above)
            if nx + nz <= 1e-9:
                continue
            light = 0.62 + 0.38 * (nz / math.hypot(nx, nz) if nz > 0 else 0.0)
            col = tuple(int(c * light) for c in COIL) + (255,)
            cd.polygon([P(ax, y0, az), P(bx, y0, bz), P(bx, y1, bz), P(ax, y1, az)], fill=col, outline=EDGE)
        cd.polygon([P(px, y1, pz) for px, pz in pts], fill=TOP, outline=EDGE)
    pillar(cd, 5, 5)
    out.convert("RGB").save(os.path.join(OUT, name))


# ---- front, straight on
def front():
    S2 = 70
    ox, oy = 100, 60
    H = H_ + 1
    im = Image.new("RGB", (5 * S2 + 200, H * S2 + 120), (24, 24, 28))
    d = ImageDraw.Draw(im)
    for u in range(5):
        for v in range(H_):
            x0 = ox + u * S2
            y0 = oy + (H - 1 - v) * S2
            d.rectangle((x0, y0, x0 + S2, y0 + S2), fill=kind("s", u, v), outline=G)
    t2 = int(FRAME * S2)
    wx0, wx1 = ox + 1 * S2, ox + 4 * S2
    wy0, wy1 = oy + (H - 1 - 7) * S2, oy + (H - 1 - 2) * S2 + S2
    d.rectangle((wx0, wy0, wx1, wy0 + t2), fill=AMBER)
    d.rectangle((wx0, wy1 - t2, wx1, wy1), fill=AMBER)
    d.rectangle((wx0, wy0, wx0 + t2, wy1), fill=AMBER)
    d.rectangle((wx1 - t2, wy0, wx1, wy1), fill=AMBER)
    for u in range(1, 4):
        d.rectangle((ox + u * S2, oy, ox + u * S2 + S2, oy + S2), fill=COIL, outline=(250, 190, 130))
    for cx in (0, 5):
        px = ox + cx * S2
        d.rectangle((px - S2 // 4, oy + S2, px + S2 // 4, oy + H * S2), fill=PT[:3], outline=PE[:3])
        d.rectangle((px - S2 // 2, oy + S2, px + S2 // 2, oy + 2 * S2), fill=PT[:3], outline=PE[:3])          # the cap
        d.rectangle((px - S2 // 2, oy + (H - 1) * S2, px + S2 // 2, oy + H * S2), fill=PT[:3], outline=PE[:3])  # the foot
    d.text((10, 8), "FRONT (south), straight on", fill=(230, 230, 236))
    im.save(os.path.join(OUT, "view_front.png"))


# ---- from above
def topdown():
    S3 = 90
    ox, oy = 100, 70
    im = Image.new("RGB", (5 * S3 + 200, 5 * S3 + 140), (24, 24, 28))
    d = ImageDraw.Draw(im)
    for x in range(5):
        for z in range(5):
            d.rectangle((ox + x * S3, oy + z * S3, ox + x * S3 + S3, oy + z * S3 + S3), fill=roof_kind(x, z), outline=G)
    for _, pts in coil_cells():
        d.polygon([(ox + px * S3, oy + pz * S3) for px, pz in pts], fill=COIL, outline=(250, 190, 130))
    for cx in (0, 5):
        for cz in (0, 5):
            px, pz = ox + cx * S3, oy + cz * S3
            d.rectangle((px - S3 // 2, pz - S3 // 2, px + S3 // 2, pz + S3 // 2), fill=PT[:3], outline=PE[:3])   # the cap, a block wide
            d.rectangle((px - S3 // 4, pz - S3 // 4, px + S3 // 4, pz + S3 // 4), fill=(110, 126, 205), outline=PE[:3])
    d.text((10, 8), "TOP-DOWN (front at the bottom): the cap of each pillar is a full block wide, centred on the corner", fill=(230, 230, 236))
    im.save(os.path.join(OUT, "view_topdown.png"))


if __name__ == "__main__":
    iso()
    iso(CYAN, "view_iso_capacitor.png")
    front()
    topdown()
