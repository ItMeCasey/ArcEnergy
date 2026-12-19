"""Unified asset generator for Arc Energy. Reruns produce byte-identical outputs.

Run: python scripts/make_assets.py
- Loose multiblock building blocks & ores: crisp 16x16x16 standard blocks
- Machines (arc_pulverizer, resonance_refiner) & loose pylon parts (pylon_base, pylon_mast, pylon_crown): Arc-style 3D models via model_kit.py
- Item icons: crisp 32x32 pixel art + recolored vanilla guide book from 26.3 client jar
- Formed multiblocks & pylons: 128x256 structure.png atlas (4x8 tiles of 32x32)
"""
import colorsys
import json
import math
import random
import sys
import zipfile
import zlib
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import model_kit as kit
from model_kit import box, ring

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "version-26.3" / "src" / "main" / "resources"
MOD = "arc_energy"
ASSETS = RES / "assets" / MOD

# Canonical Arc Energy palette
METAL = (58, 61, 70)
TRIM = (104, 109, 122)
STEEL = (142, 148, 160)
DARK = (32, 34, 42)
BLACK = (16, 18, 24)
COPPER = (198, 110, 64)
COPPER_D = (132, 68, 38)
BRASS = (212, 168, 60)
GOLD = (226, 176, 58)
CYAN = (46, 196, 214)
CYAN_L = (185, 246, 255)
VIOLET = (156, 82, 226)
VIOLET_L = (218, 164, 255)
AMBER = (240, 170, 50)
AMBER_L = (255, 226, 130)
EMERALD = (64, 212, 114)
EMERALD_L = (170, 250, 195)
GREEN = (70, 210, 110)
OFF = (44, 56, 66)

FACING = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}}


def rng(name):
    return random.Random(zlib.crc32(name.encode()))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3])


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def save(img, *parts):
    path = ASSETS / Path(*parts)
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


# ==============================================================================
# 1. 3D MODELS (Arc-style PPU=4, zero coplanar overlaps)
# ==============================================================================

def plinth():
    """Standard Arc machine plinth: inset black base, metal slab, dark deck, 4 corner trim feet."""
    e = [
        box([0.25, 0, 0.25], [15.75, 0.5, 15.75], "black"),
        box([0, 0.5, 0], [16, 1.6, 16], "metal"),
        box([0.6, 1.6, 0.6], [15.4, 2.0, 15.4], "dark"),
    ]
    for x in (0.0, 13.6):
        for z in (0.0, 13.6):
            e.append(box([x, 1.62, z], [x + 2.4, 2.3, z + 2.4], "trim"))
    return e


def glow(on, mat="cyan"):
    return (mat, True) if on else ("off", False)


def arc_pulverizer(lit=False):
    """Heavy crushing mill: plinth, framed front crusher chamber behind glass, top ore hopper, side copper ribs."""
    e = plinth()
    # main body & overhanging cap
    e += [
        box([1.0, 2.0, 1.0], [15.0, 10.6, 15.0], "metal"),
        box([0.8, 10.6, 0.8], [15.2, 11.4, 15.2], "trim"),
    ]
    # front recessed crusher bay (z=0.4..1.0): black backplate, 4 non-overlapping frame bars, twin rollers, glass pane
    e += [
        box([3.4, 3.3, 0.85], [12.6, 9.1, 1.0], "black"),
        box([2.8, 9.1, 0.4], [13.2, 9.8, 1.0], "trim"),
        box([2.8, 2.6, 0.4], [13.2, 3.3, 1.0], "trim"),
        box([2.8, 3.3, 0.4], [3.4, 9.1, 1.0], "trim"),
        box([12.6, 3.3, 0.4], [13.2, 9.1, 1.0], "trim"),
    ]
    # twin internal crusher rollers + glowing arc spark between them
    m_arc, g_arc = glow(lit, "cyan")
    m_lamp, g_lamp = glow(lit, "lamp")
    e += [
        box([4.0, 6.4, 0.58], [12.0, 7.6, 0.84], "bronze"),
        box([4.0, 4.6, 0.58], [12.0, 5.8, 0.84], "steel"),
        box([4.4, 5.8, 0.62], [11.6, 6.4, 0.80], m_arc, g_arc),
        box([3.4, 3.3, 0.45], [12.6, 9.1, 0.55], "glass"),
        # front status lamps on the cap
        box([4.2, 10.8, 0.65], [6.6, 11.2, 0.80], m_arc, g_arc),
        box([9.4, 10.8, 0.65], [11.8, 11.2, 0.80], m_lamp, g_lamp),
    ]
    # side copper cooling ribs (9 ribs each side) + lower/upper trim rails
    for i in range(9):
        z = 2.4 + i * 1.25
        for x0, x1 in ((0.18, 1.0), (15.0, 15.82)):
            e.append(box([x0, 3.4, z], [x1, 9.6, z + 0.65], "copper"))
    for x0, x1 in ((0.06, 1.0), (15.0, 15.94)):
        e += [
            box([x0, 2.6, 2.0], [x1, 3.4, 14.0], "trim"),
            box([x0, 9.6, 2.0], [x1, 10.4, 14.0], "trim"),
        ]
    # back louvered vent, gold FE terminals, lower hazard trim
    e += [
        box([4.0, 3.6, 15.0], [12.0, 9.6, 15.3], "vent"),
        box([2.2, 4.0, 15.0], [3.2, 5.4, 15.25], "gold"),
        box([12.8, 4.0, 15.0], [13.8, 5.4, 15.25], "gold"),
        box([4.4, 2.4, 15.0], [11.6, 3.2, 15.2], "hazard"),
    ]
    # top stepped ore hopper (y=11.4..16.0)
    e += [
        box([3.0, 11.4, 3.0], [13.0, 12.6, 13.0], "dark"),
        box([2.4, 12.6, 2.4], [13.6, 14.4, 13.6], "metal"),
        box([2.0, 14.4, 2.0], [14.0, 15.4, 14.0], "trim"),
        box([2.6, 15.4, 2.6], [13.4, 15.9, 13.4], "brass"),
        box([3.6, 15.9, 3.6], [12.4, 16.0, 12.4], "black"),
        box([3.4, 13.0, 2.1], [12.6, 13.6, 2.4], m_arc, g_arc),
        box([3.4, 13.0, 13.6], [12.6, 13.6, 13.9], m_arc, g_arc),
    ]
    return e


def resonance_refiner(lit=False):
    """Dual-catalyst resonance chamber atop a heavy Arc console base."""
    e = plinth()
    m_c, g_c = glow(lit, "cyan")
    m_v, g_v = glow(lit, "violet")
    # lower console body & cap
    e += [
        box([1.0, 2.0, 1.0], [15.0, 8.4, 15.0], "metal"),
        box([0.8, 8.4, 0.8], [15.2, 9.2, 15.2], "trim"),
    ]
    # front framed telemetry display (z=0.4..1.0)
    e += [
        box([3.2, 3.2, 0.8], [12.8, 7.6, 1.0], "black"),
        box([2.6, 7.6, 0.4], [13.4, 8.2, 1.0], "trim"),
        box([2.6, 2.6, 0.4], [13.4, 3.2, 1.0], "trim"),
        box([2.6, 3.2, 0.4], [3.2, 7.6, 1.0], "trim"),
        box([12.8, 3.2, 0.4], [13.4, 7.6, 1.0], "trim"),
        box([4.0, 5.8, 0.55], [9.2, 6.8, 0.8], m_c, g_c),
        box([4.0, 4.0, 0.55], [9.2, 5.0, 0.8], m_v, g_v),
        box([10.2, 4.0, 0.55], [11.8, 6.8, 0.8], "steel"),
    ]
    # side copper cooling ribs + twin resonance feed pods (cyan left, violet right)
    for i in range(7):
        z = 2.5 + i * 1.65
        for x0, x1 in ((0.18, 1.0), (15.0, 15.82)):
            e.append(box([x0, 3.4, z], [x1, 7.4, z + 0.65], "copper"))
    for x0, x1 in ((0.06, 1.0), (15.0, 15.94)):
        e += [
            box([x0, 2.6, 2.0], [x1, 3.4, 14.0], "trim"),
            box([x0, 7.4, 2.0], [x1, 8.2, 14.0], "trim"),
        ]
    # back vent & gold FE lugs
    e += [
        box([4.2, 3.2, 15.0], [11.8, 7.6, 15.3], "vent"),
        box([2.2, 3.6, 15.0], [3.2, 5.0, 15.25], "gold"),
        box([12.8, 3.6, 15.0], [13.8, 5.0, 15.25], "gold"),
    ]
    # upper vertical resonance chamber (y=9.2..16.0)
    e += ring(9.2, 9.9, 5.0, "brass")
    # glowing central plasma core (cyan center + violet outer collar)
    e += [
        box([6.9, 9.9, 6.9], [9.1, 14.8, 9.1], m_v, g_v),
        box([7.3, 10.25, 6.75], [8.7, 14.45, 6.9], m_c, g_c),
        box([7.3, 10.25, 9.1], [8.7, 14.45, 9.25], m_c, g_c),
    ]
    # 5 stacked copper induction rings around the chamber
    for idx in range(5):
        y0 = 10.2 + idx * 0.92
        e += ring(y0, y0 + 0.44, 3.9, "copper")
    # 4 vertical steel cage posts + octagonal top cap + twin brass electrodes
    for x in (4.1, 11.1):
        for z in (4.1, 11.1):
            e.append(box([x, 9.9, z], [x + 0.8, 14.8, z + 0.8], "steel"))
    e += ring(14.8, 15.45, 4.9, "trim")
    e += [
        box([4.2, 15.45, 7.2], [5.4, 16.0, 8.8], "brass"),
        box([10.6, 15.45, 7.2], [11.8, 16.0, 8.8], "brass"),
        box([7.3, 15.45, 7.3], [8.7, 15.9, 8.7], m_c, g_c),
    ]
    # two small side accumulator cells on deck corners
    e += [
        box([1.8, 9.2, 1.8], [3.6, 11.2, 3.6], "dark"),
        box([2.1, 11.2, 2.1], [3.3, 11.7, 3.3], m_c, g_c),
        box([12.4, 9.2, 1.8], [14.2, 11.2, 3.6], "dark"),
        box([12.7, 11.2, 2.1], [13.9, 11.7, 3.3], m_v, g_v),
    ]
    return e


def pylon_base():
    """Heavy anchored footing with brass waist, front telemetry gauge, and copper mast socket."""
    e = plinth()
    # heavy corner anchor buttresses
    for x in (0.7, 12.5):
        for z in (0.7, 12.5):
            e.append(box([x, 2.02, z], [x + 2.8, 4.2, z + 2.8], "trim"))
    # stepped pedestal body
    e += [
        box([1.6, 2.0, 1.6], [14.4, 9.8, 14.4], "metal"),
        box([1.2, 5.6, 1.2], [14.8, 6.8, 14.8], "brass"),
        box([1.0, 9.8, 1.0], [15.0, 11.0, 15.0], "trim"),
    ]
    # front status gauge + rear vent + side gold terminals
    e += [
        box([4.8, 2.9, 1.2], [11.2, 5.0, 1.62], "black"),
        box([4.3, 5.0, 0.9], [11.7, 5.5, 1.6], "trim"),
        box([4.3, 2.4, 0.9], [11.7, 2.9, 1.6], "trim"),
        box([4.3, 2.9, 0.9], [4.8, 5.0, 1.6], "trim"),
        box([11.2, 2.9, 0.9], [11.7, 5.0, 1.6], "trim"),
        box([5.5, 3.4, 1.0], [8.8, 4.5, 1.2], "cyan", True),
        box([9.4, 3.4, 1.0], [10.6, 4.5, 1.2], "amber", True),
        box([5.0, 2.8, 14.4], [11.0, 5.2, 14.7], "vent"),
        box([5.2, 7.2, 14.4], [10.8, 9.2, 14.7], "vent"),
    ]
    for z in (4.5, 9.5):
        for x0, x1 in ((1.3, 1.6), (14.4, 14.7)):
            e.append(box([x0, 7.4, z], [x1, 9.0, z + 1.8], "gold"))
    # upper socket collar & mast coupler (y=11.0..16.0)
    e += ring(11.0, 12.2, 5.4, "copper")
    e += [
        box([3.2, 12.24, 3.2], [12.8, 14.76, 12.8], "dark"),
        box([2.8, 14.8, 2.8], [13.2, 15.96, 13.2], "trim"),
        box([6.4, 12.2, 6.4], [9.6, 16.0, 9.6], "cyan", True),
    ]
    for x in (3.0, 11.4):
        for z in (3.0, 11.4):
            e.append(box([x, 12.2, z], [x + 1.6, 14.8, z + 1.6], "steel"))
    return e


def pylon_mast():
    """Open steel lattice segment around a copper-coiled cyan power spine."""
    e = [
        # bottom & top flanged coupling collars
        box([2.4, 0.0, 2.4], [13.6, 1.2, 13.6], "trim"),
        box([3.0, 1.2, 3.0], [13.0, 1.8, 13.0], "brass"),
        box([3.0, 14.2, 3.0], [13.0, 14.8, 13.0], "brass"),
        box([2.4, 14.8, 2.4], [13.6, 16.0, 13.6], "trim"),
        # central glowing power core
        box([6.6, 1.8, 6.6], [9.4, 14.2, 9.4], "cyan", True),
    ]
    # 4 vertical corner struts + copper inlay ribs
    for x in (3.2, 11.4):
        for z in (3.2, 11.4):
            e.append(box([x, 1.8, z], [x + 1.4, 14.2, z + 1.4], "metal"))
    for x in (2.9, 12.7):
        for z in (3.5, 11.7):
            e.append(box([x, 2.0, z], [x + 0.4, 14.0, z + 0.8], "copper"))
    # 3 horizontal truss braces
    for y in (4.2, 7.6, 11.0):
        e += [
            box([3.4, y, 3.4], [12.6, y + 0.8, 4.2], "trim"),
            box([3.4, y, 11.8], [12.6, y + 0.8, 12.6], "trim"),
            box([3.4, y, 4.2], [4.2, y + 0.8, 11.8], "trim"),
            box([11.8, y, 4.2], [12.6, y + 0.8, 11.8], "trim"),
        ]
    # 4 copper induction rings along the spine
    for y in (3.0, 5.8, 9.4, 12.4):
        e += ring(y, y + 0.7, 2.6, "copper")
    return e


def pylon_crown():
    """Tesla discharge crown: flanged base, 4 copper emitter pods with steel prongs, caged plasma core."""
    e = [
        box([2.2, 0.0, 2.2], [13.8, 1.2, 13.8], "trim"),
        box([2.8, 1.2, 2.8], [13.2, 2.2, 13.2], "brass"),
        box([3.8, 2.22, 3.8], [12.2, 3.6, 12.2], "dark"),
        # central plasma core
        box([6.0, 4.2, 6.0], [10.0, 9.6, 10.0], "cyan", True),
        box([6.8, 9.6, 6.8], [9.2, 11.4, 9.2], "cyan_bright", True),
    ]
    # 4 steel cage bars around the core + top crown ring
    for x in (5.0, 10.2):
        for z in (5.0, 10.2):
            e.append(box([x, 3.6, z], [x + 0.8, 11.4, z + 0.8], "steel"))
    e += ring(11.4, 12.4, 4.6, "trim")
    e.append(box([6.4, 12.4, 6.4], [9.6, 13.6, 9.6], "cyan", True))
    # 4 corner copper-wound emitter pods with tall lightning prongs
    for x in (0.8, 11.6):
        for z in (0.8, 11.6):
            e += [
                box([x, 2.2, z], [x + 3.6, 3.4, z + 3.6], "trim"),
                box([x + 0.4, 3.4, z + 0.4], [x + 3.2, 8.8, z + 3.2], "copper"),
                box([x + 0.2, 8.8, z + 0.2], [x + 3.4, 9.8, z + 3.4], "trim"),
                box([x + 1.1, 9.8, z + 1.1], [x + 2.5, 14.6, z + 2.5], "steel"),
                box([x + 1.2, 14.6, z + 1.2], [x + 2.4, 16.0, z + 2.4], "cyan_bright", True),
            ]
    return e


def arc_infuser(lit=False):
    """Open-frame alloy induction foundry: low bedplate, left caged infusion tank, open molten crucible, rear gantry & overhead plasma injector."""
    m_c, g_c = glow(lit, "cyan")
    m_a, g_a = glow(lit, "amber")
    m_molten, g_molten = ("ember", True) if lit else ("bronze", False)
    m_tip, g_tip = ("cyan_bright", True) if lit else ("off", False)

    # Low open foundry deck (y=0.0..2.4)
    e = [
        box([0.5, 0.0, 0.5], [15.5, 0.6, 15.5], "black"),
        box([0.2, 0.6, 0.6], [15.8, 2.0, 15.4], "metal"),
        box([0.8, 2.0, 1.2], [15.2, 2.4, 14.8], "dark"),
    ]
    for x in (0.0, 13.6):
        for z in (0.4, 13.2):
            e.append(box([x, 0.62, z], [x + 2.4, 2.5, z + 2.4], "trim"))
    e += [
        box([3.6, 0.7, 0.2], [12.4, 2.1, 0.6], "dark"),
        box([4.2, 1.1, 0.1], [7.2, 1.7, 0.2], m_c, g_c),
        box([8.8, 1.1, 0.1], [11.8, 1.7, 0.2], m_a, g_a),
    ]

    # Left side: vertical caged infusion reservoir (x=1.0..5.4, z=3.6..9.6)
    e += [
        box([1.0, 2.4, 3.6], [5.4, 3.6, 9.6], "trim"),
        box([1.3, 3.6, 3.9], [5.1, 4.2, 9.3], "brass"),
        box([2.0, 4.2, 4.6], [4.4, 12.2, 8.6], m_c, g_c),
    ]
    for rx in (1.35, 4.50):
        for rz in (3.95, 8.70):
            e.append(box([rx, 4.2, rz], [rx + 0.55, 12.2, rz + 0.55], "steel"))
    for y0, y1 in ((6.7, 7.3), (9.3, 9.9)):
        e += [
            box([1.25, y0, 3.85], [5.15, y1, 4.10], "brass"),
            box([1.25, y0, 9.10], [5.15, y1, 9.35], "brass"),
            box([1.25, y0, 4.10], [1.50, y1, 9.10], "brass"),
            box([4.90, y0, 4.10], [5.15, y1, 9.10], "brass"),
        ]
    e += [
        box([1.3, 12.2, 3.9], [5.1, 12.8, 9.3], "brass"),
        box([1.0, 12.8, 3.6], [5.4, 13.8, 9.6], "trim"),
        box([1.8, 13.8, 4.6], [4.6, 14.8, 8.6], "metal"),
        box([2.3, 14.8, 5.1], [4.1, 15.5, 8.1], "dark"),
    ]

    # Right-center: open alloy crucible hearth (x=6.6..14.6, z=2.6..10.6)
    e += [
        box([7.0, 2.4, 3.0], [14.2, 3.6, 10.2], "dark"),
        box([6.6, 3.6, 2.6], [14.6, 4.8, 10.6], "copper"),
        box([7.8, 4.8, 3.8], [13.4, 5.3, 9.4], "black"),
        box([7.82, 5.3, 3.82], [13.38, 6.0, 9.38], m_molten, g_molten),
        # rim walls
        box([6.8, 4.8, 2.8], [14.4, 6.35, 3.8], "trim"),
        box([6.8, 4.8, 9.4], [14.4, 6.35, 10.4], "trim"),
        box([6.8, 4.8, 3.8], [7.8, 6.35, 9.4], "trim"),
        box([13.4, 4.8, 3.8], [14.4, 6.35, 9.4], "trim"),
        # brass cap rails
        box([6.8, 6.35, 2.8], [14.4, 6.7, 3.8], "brass"),
        box([6.8, 6.35, 9.4], [14.4, 6.7, 10.4], "brass"),
        box([6.8, 6.35, 3.8], [7.8, 6.7, 9.4], "brass"),
        box([13.4, 6.35, 3.8], [14.4, 6.7, 9.4], "brass"),
        # front cast-ingot spout lip
        box([9.3, 4.85, 1.9], [11.9, 5.7, 2.8], "steel"),
    ]

    # Rear structural gantry pillar & heatsink (z=11.0..15.0)
    e += [
        box([11.8, 2.4, 11.4], [14.6, 14.0, 14.6], "metal"),
        box([11.6, 7.8, 11.2], [14.8, 8.8, 14.8], "brass"),
        box([11.4, 14.0, 11.0], [15.0, 15.4, 15.0], "trim"),
        box([5.4, 2.4, 11.6], [11.8, 7.6, 14.4], "dark"),
        box([6.2, 3.2, 14.4], [11.0, 7.0, 14.8], "vent"),
        box([6.2, 2.4, 14.4], [11.0, 3.1, 14.7], "hazard"),
        box([12.2, 3.4, 14.6], [13.1, 5.0, 15.0], "gold"),
        box([13.4, 3.4, 14.6], [14.3, 5.0, 15.0], "gold"),
    ]

    # Overhead cantilever injector arm, emitter head & copper transfer pipe
    e += [
        box([9.2, 13.8, 11.4], [11.4, 15.2, 14.4], "metal"),
        box([9.4, 13.8, 5.2], [11.8, 15.0, 11.4], "metal"),
        box([9.8, 15.0, 5.6], [11.4, 15.6, 11.2], "brass"),
        # downward emitter head centered at (10.6, 6.6)
        box([9.0, 12.2, 5.0], [12.2, 13.8, 8.2], "trim"),
        box([9.4, 11.1, 5.4], [11.8, 12.2, 7.8], "copper"),
        box([9.8, 10.3, 5.8], [11.4, 11.1, 7.4], "brass"),
        box([10.15, 9.75, 6.15], [11.05, 10.3, 7.05], m_tip, g_tip),
        # copper transfer pipe from reservoir (x=5.4) to emitter collar (x=9.0)
        box([5.4, 12.5, 5.9], [9.0, 13.5, 7.3], "copper"),
        box([5.6, 12.35, 5.75], [6.1, 13.65, 7.45], "brass"),
        box([8.3, 12.35, 5.75], [8.8, 13.65, 7.45], "brass"),
    ]

    if lit:
        e += [
            box([10.35, 6.0, 6.35], [10.85, 9.75, 6.85], "cyan_bright", True),
            box([9.4, 6.0, 5.4], [11.8, 6.28, 7.8], "cyan", True),
        ]
    return e


MODELS_3D = {
    "arc_pulverizer": lambda: arc_pulverizer(False),
    "arc_pulverizer_lit": lambda: arc_pulverizer(True),
    "resonance_refiner": lambda: resonance_refiner(False),
    "resonance_refiner_lit": lambda: resonance_refiner(True),
    "arc_infuser": lambda: arc_infuser(False),
    "arc_infuser_lit": lambda: arc_infuser(True),
    "pylon_base": pylon_base,
    "pylon_mast": pylon_mast,
    "pylon_crown": pylon_crown,
}


# ==============================================================================
# 2. STANDARD 16x16x16 BLOCK TEXTURES (opaque, crisp texel art, Arc palette)
# ==============================================================================

def fill_rect(img, x0, y0, x1, y1, color, grain=5, seed="x"):
    r = rng(seed + f"_{x0}_{y0}_{x1}_{y1}")
    px = img.load()
    for y in range(y0, y1):
        for x in range(x0, x1):
            g = r.randint(-grain, grain)
            px[x, y] = tuple(max(0, min(255, c + g)) for c in color[:3]) + (255,)


def bevel16(img, x0, y0, x1, y1, color, seed="b"):
    fill_rect(img, x0, y0, x1, y1, color, grain=4, seed=seed)
    px = img.load()
    for x in range(x0, x1):
        px[x, y0] = shade(color, 1.30) + (255,)
        px[x, y1 - 1] = shade(color, 0.58) + (255,)
    for y in range(y0, y1):
        px[x0, y] = shade(color, 1.18) + (255,)
        px[x1 - 1, y] = shade(color, 0.68) + (255,)


def tex_casing_16():
    """Calm, crisp 16x16 riveted gunmetal plate."""
    img = Image.new("RGBA", (16, 16))
    bevel16(img, 0, 0, 16, 16, METAL, "casing16")
    px = img.load()
    # subtle inner seam and 4 corner rivets
    for x in range(2, 14):
        px[x, 7] = shade(METAL, 0.78) + (255,)
        px[x, 8] = shade(METAL, 1.12) + (255,)
    for rx, ry in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px[rx, ry] = shade(TRIM, 1.25) + (255,)
    return img


def tex_glass_16():
    """Loose Arc Glass: 1px solid beveled outer frame, clear pale-cyan center with crisp glints."""
    img = Image.new("RGBA", (16, 16), (150, 218, 240, 18))
    px = img.load()
    for i in range(16):
        px[i, 0] = (200, 238, 250, 255)
        px[0, i] = (200, 238, 250, 255)
        px[i, 15] = (92, 138, 160, 255)
        px[15, i] = (92, 138, 160, 255)
    for k in range(3, 8):
        px[k, 10 - k] = (235, 252, 255, 72)
    for k in range(9, 13):
        px[k, 21 - k] = (235, 252, 255, 64)
    return img


def tex_coil_core_side_16():
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    r = rng("coilside16")
    for y in range(16):
        for x in range(16):
            if y in (0, 1, 14, 15):
                c = shade(TRIM if y in (1, 14) else DARK, 1.0 + r.uniform(-0.06, 0.06))
                px[x, y] = c + (255,)
            elif x in (7, 8):
                c = CYAN_L if y % 3 == 0 else CYAN
                px[x, y] = c + (255,)
            elif x in (6, 9):
                px[x, y] = BLACK + (255,)
            else:
                # vertical copper turns
                f = (1.28, 1.0, 0.65)[x % 3]
                px[x, y] = shade(COPPER, f + r.uniform(-0.05, 0.05)) + (255,)
    return img


def tex_coil_core_top_16():
    img = Image.new("RGBA", (16, 16))
    bevel16(img, 0, 0, 16, 16, METAL, "coiltop16")
    d = ImageDraw.Draw(img)
    d.rectangle((2, 2, 13, 13), fill=COPPER_D + (255,), outline=BLACK + (255,))
    d.rectangle((3, 3, 12, 12), fill=COPPER + (255,))
    d.rectangle((5, 5, 10, 10), fill=BLACK + (255,))
    d.rectangle((6, 6, 9, 9), fill=CYAN + (255,))
    d.rectangle((7, 7, 8, 8), fill=CYAN_L + (255,))
    px = img.load()
    for rx, ry in ((1, 1), (14, 1), (1, 14), (14, 14)):
        px[rx, ry] = BRASS + (255,)
    return img


def tex_stabilizer_frame_16():
    img = Image.new("RGBA", (16, 16))
    fill_rect(img, 0, 0, 16, 16, BLACK, grain=2, seed="stab16")
    d = ImageDraw.Draw(img)
    # outer frame + diagonal violet conduits + central stabilizer crystal
    d.rectangle((0, 0, 15, 15), outline=TRIM + (255,))
    d.rectangle((1, 1, 14, 14), outline=METAL + (255,))
    d.line((2, 2, 13, 13), fill=VIOLET + (255,))
    d.line((2, 13, 13, 2), fill=VIOLET + (255,))
    d.rectangle((5, 5, 10, 10), fill=shade(VIOLET, 0.7) + (255,), outline=TRIM + (255,))
    d.rectangle((6, 6, 9, 9), fill=VIOLET + (255,))
    d.rectangle((7, 7, 8, 8), fill=VIOLET_L + (255,))
    # heavy corner blocks
    for x, y in ((0, 0), (13, 0), (0, 13), (13, 13)):
        d.rectangle((x, y, x + 2, y + 2), fill=TRIM + (255,))
    return img


def tex_matrix_bus_side_16():
    img = tex_casing_16()
    d = ImageDraw.Draw(img)
    d.rectangle((3, 3, 12, 12), fill=BLACK + (255,), outline=STEEL + (255,))
    d.rectangle((4, 4, 11, 11), outline=DARK + (255,))
    d.rectangle((6, 6, 9, 9), fill=CYAN + (255,))
    d.rectangle((7, 7, 8, 8), fill=CYAN_L + (255,))
    return img


def tex_matrix_bus_top_16():
    img = tex_casing_16()
    d = ImageDraw.Draw(img)
    d.rectangle((3, 3, 12, 12), fill=DARK + (255,), outline=TRIM + (255,))
    for y in (5, 7, 9, 11):
        d.line((4, y, 11, y), fill=BLACK + (255,))
        d.line((4, y - 1, 11, y - 1), fill=COPPER + (255,))
    return img


def tex_controller_16(capacitor=False):
    img = tex_casing_16()
    d = ImageDraw.Draw(img)
    header = CYAN if capacitor else AMBER
    screen = VIOLET if capacitor else CYAN
    lamp2 = AMBER if capacitor else VIOLET
    d.rectangle((2, 1, 13, 2), fill=header + (255,))
    d.rectangle((2, 4, 13, 9), fill=BLACK + (255,), outline=TRIM + (255,))
    d.line((4, 5, 11, 5), fill=screen + (255,))
    d.line((4, 7, 9, 7), fill=screen + (255,))
    # 3 LEDs + keypad
    d.point((3, 11), fill=screen + (255,))
    d.point((5, 11), fill=lamp2 + (255,))
    d.point((7, 11), fill=GREEN + (255,))
    for i in range(4):
        d.rectangle((3 + i * 3, 13, 4 + i * 3, 14), fill=STEEL + (255,))
    return img


def tex_ore_16(crystal_color, crystal_hi, name):
    """Deepslate-toned rock with crisp faceted crystal pockets (100% opaque)."""
    base = (68, 70, 78)
    img = Image.new("RGBA", (16, 16))
    r = rng(name)
    px = img.load()
    for y in range(16):
        for x in range(16):
            strata = -6 if (y % 4 == 0) else 4 if (y % 4 == 2) else 0
            g = r.randint(-7, 7) + strata
            px[x, y] = tuple(max(24, min(115, c + g)) for c in base) + (255,)
    clusters = [(3, 3), (11, 4), (6, 9), (12, 12), (3, 12)]
    for cx, cy in clusters:
        for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
            if 0 <= cx + dx < 16 and 0 <= cy + dy < 16:
                px[cx + dx, cy + dy] = shade(base, 0.58) + (255,)
        for dx, dy in ((0, 0), (1, 0), (0, 1)):
            if 0 <= cx + dx < 16 and 0 <= cy + dy < 16:
                px[cx + dx, cy + dy] = shade(crystal_color, 0.9 + r.uniform(-0.1, 0.15)) + (255,)
        px[cx, cy] = crystal_hi + (255,)
    return img


# ==============================================================================
# 3. 32x32 PIXEL-ART ITEM ICONS + GUIDE BOOK FROM 26.3 JAR
# ==============================================================================

def draw_outline(img, outline_color=(14, 15, 22, 255)):
    """Adds a crisp 1px dark silhouette outline around opaque pixels."""
    w, h = img.size
    src = img.copy()
    spx = src.load()
    dpx = img.load()
    for y in range(h):
        for x in range(w):
            if spx[x, y][3] > 0:
                continue
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and spx[nx, ny][3] > 0:
                    dpx[x, y] = outline_color
                    break


def icon_dust(color, hi, name):
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    r = rng(name)
    for y in range(11, 27):
        for x in range(5, 27):
            # mound silhouette
            dx = abs(x - 15.5) / 10.5
            dy = (26 - y) / 15.0
            if dx * 0.85 + dy <= 1.05 and (y < 25 or r.random() < 0.7):
                f = 0.55 if y > 23 else (1.15 if x + y < 34 else 0.9)
                px[x, y] = shade(color, f + r.uniform(-0.12, 0.15)) + (255,)
    for sx, sy in ((14, 14), (16, 15), (12, 18), (18, 19), (15, 21), (10, 22), (20, 22)):
        px[sx, sy] = hi + (255,)
    draw_outline(img)
    return img


def icon_crystal(color, hi):
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(16, 3), (22, 11), (20, 27), (12, 27), (10, 11)], fill=shade(color, 0.85) + (255,))
    d.polygon([(16, 3), (22, 11), (16, 14), (10, 11)], fill=shade(color, 1.15) + (255,))
    d.polygon([(16, 3), (16, 27), (12, 27), (10, 11)], fill=color + (255,))
    d.line((16, 4, 16, 25), fill=hi + (255,))
    d.line((12, 12, 16, 7), fill=hi + (255,))
    draw_outline(img)
    return img


def icon_prism(color, hi):
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(16, 4), (26, 16), (16, 28), (6, 16)], fill=shade(color, 0.82) + (255,))
    d.polygon([(16, 4), (26, 16), (16, 16)], fill=shade(color, 1.12) + (255,))
    d.polygon([(16, 4), (16, 16), (6, 16)], fill=hi + (255,))
    d.polygon([(16, 10), (21, 16), (16, 22), (11, 16)], fill=shade(color, 1.05) + (255,))
    d.line((16, 11, 16, 21), fill=hi + (255,))
    draw_outline(img)
    return img


def icon_fuel_rod():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # angled capsule from bottom-left to top-right
    for i in range(18):
        x, y = 7 + i, 24 - i
        if i < 3 or i >= 15:
            d.rectangle((x - 2, y - 2, x + 2, y + 2), fill=BRASS + (255,))
            d.point((x - 1, y - 1), fill=AMBER_L + (255,))
        else:
            d.rectangle((x - 2, y - 2, x + 2, y + 2), fill=METAL + (255,))
            d.rectangle((x - 1, y - 1, x + 1, y + 1), fill=CYAN + (255,))
            if i % 3 == 0:
                d.point((x, y), fill=CYAN_L + (255,))
    draw_outline(img)
    return img


def icon_empty_fuel_rod():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # angled empty capsule: brass end caps, gunmetal frame, hollow dark interior
    for i in range(18):
        x, y = 7 + i, 24 - i
        if i < 3 or i >= 15:
            d.rectangle((x - 2, y - 2, x + 2, y + 2), fill=BRASS + (255,))
            d.point((x - 1, y - 1), fill=AMBER_L + (255,))
        else:
            d.rectangle((x - 2, y - 2, x + 2, y + 2), fill=METAL + (255,))
            d.rectangle((x - 1, y - 1, x + 1, y + 1), fill=OFF + (255,))
            if i % 4 == 0:
                d.point((x, y), fill=DARK + (255,))
    draw_outline(img)
    return img


def icon_slag():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    r = rng("slag32")
    for y in range(8, 25):
        for x in range(6, 26):
            nx = (x - 16) / 9.0
            ny = (y - 16.5) / 7.5
            if nx * nx + ny * ny + r.uniform(-0.12, 0.12) < 0.92:
                c = shade(METAL if y < 16 else DARK, r.uniform(0.75, 1.12))
                px[x, y] = c + (255,)
    for x, y in ((12, 13), (13, 14), (14, 14), (18, 17), (19, 18), (11, 19)):
        px[x, y] = VIOLET + (255,)
    draw_outline(img)
    return img


def icon_linker():
    """32x32 held Arc linker tool: ribbed grip, brass collar, gunmetal shaft, copper coil, forked head with cyan arc."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()

    def put(x, y, c):
        if 0 <= x < 32 and 0 <= y < 32:
            px[x, y] = c[:3] + (255,)

    # grip + butt cap
    for i in range(7):
        x, y = 4 + i, 27 - i
        c = shade(TRIM, 0.72 if i % 2 else 1.05)
        for dx, dy in ((0, 0), (1, 0), (0, -1), (-1, 0), (0, 1)):
            put(x + dx, y + dy, c)
    for dx, dy in ((0, 0), (1, 0), (0, -1), (1, -1)):
        put(3 + dx, 28 + dy, BRASS)
    # shaft
    for i in range(7, 19):
        x, y = 4 + i, 27 - i
        put(x, y, STEEL)
        put(x + 1, y, METAL)
        put(x, y - 1, METAL)
        put(x - 1, y, DARK)
        put(x, y + 1, DARK)
    # copper induction coil wrap
    for i in range(11, 17):
        x, y = 4 + i, 27 - i
        c = COPPER if i % 2 else COPPER_D
        for dx, dy in ((-2, 0), (2, 0), (0, -2), (0, 2), (-1, -1), (1, 1)):
            put(x + dx, y + dy, c)
    # brass emitter fork + cyan arc gap
    for dx, dy in ((22, 8), (23, 7), (24, 6), (22, 9), (25, 9), (26, 8), (24, 5), (25, 4)):
        put(dx, dy, BRASS)
    for dx, dy in ((25, 6), (26, 6), (25, 7), (24, 7)):
        put(dx, dy, CYAN)
    put(26, 5, CYAN_L)
    put(27, 6, CYAN_L)
    draw_outline(img)
    return img


def client_jar():
    for jar in sorted((ROOT.parent).glob("*/neoforge-26.3/build/moddev/artifacts/*26.3*.jar")):
        with zipfile.ZipFile(jar) as z:
            if "assets/minecraft/textures/item/written_book.png" in z.namelist():
                return jar
    raise SystemExit("No 26.3 client jar with written_book.png found")


def icon_guide_book():
    """Vanilla written_book.png recolored to dark Arc gunmetal-cyan cover, keeping gold clasp and pages."""
    with zipfile.ZipFile(client_jar()) as z:
        with z.open("assets/minecraft/textures/item/written_book.png") as f:
            image = Image.open(f).convert("RGBA")
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            # recolor red/brown cover while leaving gold clasp & cream pages intact
            if a and s > 0.25 and not (0.09 < h < 0.18):
                nr, ng, nb = colorsys.hsv_to_rgb(0.53, min(1.0, s * 0.85), v * 0.72)
                image.putpixel((x, y), (int(nr * 255), int(ng * 255), int(nb * 255), a))
    return image


# ==============================================================================
# 4. FORMED MULTIBLOCK & PYLON ATLAS (64x128, 4x8 grid of crisp 16x16 pixel-art tiles)
# ==============================================================================

T = 16

# Sampled & refined palette matching reactor_target.png
S_RECESS = (22, 24, 29)
S_DARK = (34, 37, 43)
S_PLATE = (78, 83, 90)
S_TRIM = (106, 112, 122)
S_STEEL = (138, 145, 154)
S_BRASS = (176, 138, 72)
S_BRASS_HI = (224, 192, 118)
S_BRASS_SH = (108, 80, 38)
S_COPPER = (182, 106, 66)
S_COPPER_HI = (234, 174, 128)
S_COPPER_SH = (84, 42, 24)


def _grain(base, seed, delta=4, streak_x=None):
    """Crisp 16x16 Minecrafty metal noise (optional subtle directional brush)."""
    r = rng(seed)
    img = Image.new("RGBA", (T, T))
    px = img.load()
    for y in range(T):
        row_d = r.randint(-delta // 2, delta // 2) if streak_x is True else 0
        for x in range(T):
            col_d = r.randint(-delta // 2, delta // 2) if streak_x is False else 0
            n = r.randint(-delta, delta) + row_d + col_d
            px[x, y] = tuple(max(0, min(255, v + n)) for v in base) + (255,)
    return img


def _bevel_16(base, seed, rivets=True, inset_color=None):
    img = _grain(base, seed, delta=4)
    px = img.load()
    for i in range(T):
        px[i, 0] = shade(base, 0.48) + (255,)
        px[0, i] = shade(base, 0.48) + (255,)
        px[i, T - 1] = shade(base, 0.40) + (255,)
        px[T - 1, i] = shade(base, 0.40) + (255,)
    for i in range(1, T - 1):
        px[i, 1] = shade(base, 1.24) + (255,)
        px[1, i] = shade(base, 1.15) + (255,)
        px[i, T - 2] = shade(base, 0.68) + (255,)
        px[T - 2, i] = shade(base, 0.74) + (255,)
    if inset_color:
        d = ImageDraw.Draw(img)
        d.rectangle((2, 2, T - 3, T - 3), outline=inset_color + (255,))
        d.rectangle((3, 3, T - 4, T - 4), outline=shade(inset_color, 0.62) + (255,))
    if rivets:
        for rx, ry in ((2, 2), (T - 3, 2), (2, T - 3), (T - 3, T - 3)):
            px[rx, ry] = shade(base, 1.22) + (255,)
    return img


def t_plate():
    """Crisp 16x16 subtle full-block gunmetal armor plating."""
    img = _grain(S_PLATE, "plate16", delta=3)
    px = img.load()
    for i in range(T):
        px[i, 0] = shade(S_PLATE, 0.88) + (255,)
        px[0, i] = shade(S_PLATE, 0.88) + (255,)
        px[i, 1] = shade(S_PLATE, 1.05) + (255,)
        px[1, i] = shade(S_PLATE, 1.05) + (255,)
    for rx, ry in ((2, 2), (T - 3, 2), (2, T - 3), (T - 3, T - 3)):
        px[rx, ry] = shade(S_PLATE, 0.82) + (255,)
    return img


def t_vent_slats():
    """100% borderless seamless 16x16 horizontal louver slats (4 bold 4px slats)."""
    img = Image.new("RGBA", (T, T))
    px = img.load()
    r = rng("ventslats16")
    for y in range(T):
        row = y % 4
        for x in range(T):
            n = r.randint(-3, 3)
            if row == 0:
                c = (14, 16, 21)
            elif row == 1:
                c = tuple(max(0, min(255, v + n)) for v in S_STEEL)
            elif row == 2:
                c = tuple(max(0, min(255, v + n)) for v in S_PLATE)
            else:
                c = S_RECESS
            px[x, y] = c + (255,)
    return img


def t_copper_wire_v():
    """100% seamless 16x16 vertical copper wiring (4 bold 4px cylindrical strands)."""
    img = _grain(S_COPPER, "cwirev16", delta=3, streak_x=False)
    px = img.load()
    strand = (0.45, 1.32, 1.02, 0.68)
    for y in range(T):
        for x in range(T):
            px[x, y] = shade(px[x, y], strand[x % 4]) + (255,)
    return img


def t_trim_h():
    """Seamless 16x16 horizontal brushed steel rail."""
    img = _grain(S_TRIM, "trimh16", delta=3, streak_x=True)
    px = img.load()
    for y in range(T):
        f = 1.0 + 0.06 * math.cos(2 * math.pi * y / T)
        for x in range(T):
            px[x, y] = shade(px[x, y], f) + (255,)
    return img


def t_trim_v():
    """Seamless 16x16 vertical brushed steel rail."""
    img = _grain(S_TRIM, "trimv16", delta=3, streak_x=False)
    px = img.load()
    for x in range(T):
        f = 1.0 + 0.06 * math.cos(2 * math.pi * x / T)
        for y in range(T):
            px[x, y] = shade(px[x, y], f) + (255,)
    return img


def t_vent_h():
    """16x16 framed horizontal louver vent."""
    img = _bevel_16(S_PLATE, "venth16", rivets=True)
    d = ImageDraw.Draw(img)
    d.rectangle((2, 2, T - 3, T - 3), fill=S_RECESS + (255,))
    for y in (3, 6, 9, 12):
        d.line((3, y, T - 4, y), fill=S_STEEL + (255,))
        d.line((3, y + 1, T - 4, y + 1), fill=shade(S_PLATE, 0.72) + (255,))
    return img


def t_plinth_side():
    """16x16 flush solid lower plinth block: steel lip, X-truss bay, copper base pipe with brass clamps, bottom curb."""
    img = Image.new("RGBA", (T, T), S_RECESS + (255,))
    px = img.load()
    d = ImageDraw.Draw(img)
    # Dark bay X-truss in y=2..8
    d.line((1, 2, 7, 8), fill=S_STEEL + (255,))
    d.line((0, 2, 6, 8), fill=S_DARK + (255,))
    d.line((1, 8, 7, 2), fill=S_STEEL + (255,))
    d.line((2, 8, 8, 2), fill=S_DARK + (255,))
    d.line((8, 2, 14, 8), fill=S_STEEL + (255,))
    d.line((7, 2, 13, 8), fill=S_DARK + (255,))
    d.line((8, 8, 14, 2), fill=S_STEEL + (255,))
    d.line((9, 8, 15, 2), fill=S_DARK + (255,))
    # 1px side posts in bay
    d.line((0, 2, 0, 8), fill=S_TRIM + (255,))
    d.line((T - 1, 2, T - 1, 8), fill=S_TRIM + (255,))
    # Upper lip (y=0..1)
    for x in range(T):
        px[x, 0] = S_DARK + (255,)
        px[x, 1] = S_STEEL + (255,)
    # Horizontal cylindrical copper base pipe (y=9..13) with brass clamps at x=3..4 and x=11..12
    pipe_prof = (0.68, 1.24, 1.02, 0.72, 0.48)
    r = rng("plinthpipe16")
    for y in range(9, 14):
        f = pipe_prof[y - 9]
        for x in range(T):
            n = r.randint(-3, 3)
            base = tuple(max(0, min(255, v + n)) for v in S_COPPER)
            px[x, y] = shade(base, f) + (255,)
    for bx in (3, 11):
        d.line((bx - 1, 9, bx - 1, 13), fill=S_RECESS + (255,))
        d.rectangle((bx, 9, bx + 1, 13), fill=S_BRASS + (255,))
        d.line((bx, 9, bx + 1, 9), fill=S_BRASS_HI + (255,))
        d.line((bx, 13, bx + 1, 13), fill=S_BRASS_SH + (255,))
    # Bottom curb (y=14..15)
    for x in range(T):
        px[x, 14] = S_TRIM + (255,)
        px[x, 15] = S_DARK + (255,)
    return img


def t_upper_truss_side():
    """16x16 flush solid upper truss block: top/bottom chords, dark bay, copper busbar with brass clamps, X-truss overlay."""
    img = Image.new("RGBA", (T, T), S_RECESS + (255,))
    px = img.load()
    d = ImageDraw.Draw(img)
    # Horizontal copper busbar in y=6..9 with brass clamp bands at x=3..4 and x=11..12
    bus_prof = (0.72, 1.26, 0.96, 0.56)
    r = rng("upperbus16")
    for y in range(6, 10):
        f = bus_prof[y - 6]
        for x in range(T):
            n = r.randint(-3, 3)
            base = tuple(max(0, min(255, v + n)) for v in S_COPPER)
            px[x, y] = shade(base, f) + (255,)
    for bx in (3, 11):
        d.line((bx - 1, 6, bx - 1, 9), fill=S_RECESS + (255,))
        d.rectangle((bx, 6, bx + 1, 9), fill=S_BRASS + (255,))
        d.line((bx, 6, bx + 1, 6), fill=S_BRASS_HI + (255,))
        d.line((bx, 9, bx + 1, 9), fill=S_BRASS_SH + (255,))
    # Crisp 2px shaded steel X-truss diagonals overlaid across y=2..13
    d.line((1, 2, 14, 13), fill=S_STEEL + (255,))
    d.line((1, 3, 13, 13), fill=S_DARK + (255,))
    d.line((1, 13, 14, 2), fill=S_STEEL + (255,))
    d.line((2, 13, 14, 3), fill=S_DARK + (255,))
    # 1px side posts
    d.line((0, 2, 0, 13), fill=S_TRIM + (255,))
    d.line((T - 1, 2, T - 1, 13), fill=S_TRIM + (255,))
    # Top chord (y=0..1) and bottom chord (y=14..15)
    for x in range(T):
        px[x, 0] = S_STEEL + (255,)
        px[x, 1] = S_TRIM + (255,)
        px[x, 14] = S_TRIM + (255,)
        px[x, 15] = S_DARK + (255,)
    return img


def t_vent_sq():
    """16x16 crisp square cross-grate for roof center."""
    img = _bevel_16(S_PLATE, "ventsq16", rivets=True)
    d = ImageDraw.Draw(img)
    d.rectangle((2, 2, T - 3, T - 3), fill=S_RECESS + (255,))
    for k in (5, 8, 11):
        d.line((k, 3, k, T - 4), fill=S_STEEL + (255,))
        d.line((3, k, T - 4, k), fill=S_STEEL + (255,))
    return img


def t_truss():
    """16x16 open cutout steel cross-truss (transparent triangles show copper busbar & backing)."""
    img = Image.new("RGBA", (T, T), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Crisp 2px shaded X-diagonals
    d.line((1, 0, T - 1, T - 2), fill=S_STEEL + (255,))
    d.line((0, 1, T - 2, T - 1), fill=S_DARK + (255,))
    d.line((0, T - 2, T - 2, 0), fill=S_STEEL + (255,))
    d.line((1, T - 1, T - 1, 1), fill=S_DARK + (255,))
    # 1px side posts + 1px top/bottom lip
    d.line((0, 0, 0, T - 1), fill=S_TRIM + (255,))
    d.line((T - 1, 0, T - 1, T - 1), fill=S_TRIM + (255,))
    d.line((0, 0, T - 1, 0), fill=S_TRIM + (255,))
    d.line((0, T - 1, T - 1, T - 1), fill=S_DARK + (255,))
    return img


def t_band():
    """16x16 antique brass girder band with specular highlight, shadow lip, and 4 subtle rivets."""
    img = _grain(S_BRASS, "band16", delta=4, streak_x=True)
    px = img.load()
    rows = (0.48, 1.32, 1.18, 1.05, 1.0, 1.0, 1.0, 1.0, 0.96, 0.92, 0.88, 0.82, 0.72, 0.60, 0.48, 0.40)
    for y in range(T):
        for x in range(T):
            px[x, y] = shade(px[x, y], rows[y]) + (255,)
    for rx in (2, 6, 10, 14):
        px[rx, 8] = S_BRASS_SH + (255,)
        px[rx, 7] = S_BRASS_HI + (255,)
    return img


def t_pillar_face():
    """16x16 flush corner column with sturdy steel rails, dark groove, and vertical copper wiring."""
    img = _grain(S_PLATE, "pface16", delta=3, streak_x=False)
    px = img.load()
    strand = (0.46, 1.30, 1.02, 0.68, 1.26, 0.62)
    for y in range(T):
        for x in range(T):
            if x == 0 or x == T - 1:
                px[x, y] = S_DARK + (255,)
            elif x < 4:
                px[x, y] = shade(S_TRIM, 1.16 if x == 1 else 0.96) + (255,)
            elif x >= 12:
                px[x, y] = shade(S_TRIM, 0.88 if x == 14 else 0.96) + (255,)
            elif x == 4 or x == 11:
                px[x, y] = S_RECESS + (255,)
            else:
                px[x, y] = shade(S_COPPER, strand[x - 5]) + (255,)
        if y in (7, 8):
            for x in range(2, T - 2):
                px[x, y] = (S_STEEL if y == 7 else S_DARK) + (255,)
    return img


def t_pillar_mid():
    """16x16 corner column mid-height brass buckle with dark louver waist."""
    img = t_pillar_face()
    px = img.load()
    for y in range(3, 13):
        for x in range(T):
            if x == 0 or x == T - 1:
                c = S_BRASS_SH if y in (3, 4, 5, 10, 11, 12) else S_RECESS
            elif y in (3, 10):
                c = S_BRASS_HI
            elif y in (4, 11):
                c = S_BRASS
            elif y in (5, 12):
                c = S_BRASS_SH
            elif y in (6, 8):
                c = S_RECESS
            elif y == 7:
                c = S_STEEL
            else:
                c = S_DARK
            px[x, y] = c + (255,)
    return img


def t_coil_h(turns=4):
    """16x16 bold Minecrafty copper coil windings (4 cylindrical 4px turns)."""
    img = _grain(S_COPPER, "coilh16", delta=4, streak_x=True)
    px = img.load()
    step = T // turns
    profile = (1.30, 1.06, 0.72, 0.36)
    for y in range(T):
        f = profile[y % step]
        for x in range(T):
            px[x, y] = shade(px[x, y], f) + (255,)
    return img


def t_pipe():
    """16x16 full-height horizontal cylindrical copper pipe with 2 brass clamping bands."""
    img = _grain(S_COPPER, "pipe16", delta=3, streak_x=True)
    px = img.load()
    for y in range(T):
        u = y / float(T - 1)
        f = 0.50 + 0.88 * math.sin(u * math.pi)
        for x in range(T):
            px[x, y] = shade(px[x, y], f) + (255,)
    d = ImageDraw.Draw(img)
    for bx in (3, 11):
        d.rectangle((bx, 0, bx + 1, T - 1), fill=S_BRASS + (255,))
        d.point((bx, 1), fill=S_BRASS_HI + (255,))
        d.point((bx + 1, 1), fill=S_BRASS_HI + (255,))
        d.point((bx, T - 2), fill=S_BRASS_SH + (255,))
        d.point((bx + 1, T - 2), fill=S_BRASS_SH + (255,))
        d.line((bx - 1, 0, bx - 1, T - 1), fill=S_RECESS + (255,))
    return img


def t_glass_clear():
    """16x16 borderless subtle cyan-tinted clear glass with crisp pixel glint."""
    img = Image.new("RGBA", (T, T), (145, 218, 242, 12))
    px = img.load()
    for k in range(3, 8):
        px[k, 10 - k] = (235, 252, 255, 42)
    for k in range(9, 13):
        px[k, 21 - k] = (235, 252, 255, 32)
    return img


def t_glow(color, hi, seed="glow16"):
    img = _grain(shade(color, 0.78), seed, delta=5)
    d = ImageDraw.Draw(img)
    d.rectangle((2, 2, T - 3, T - 3), fill=color + (255,))
    d.rectangle((4, 4, T - 5, T - 5), fill=hi + (255,))
    return img


def t_console(capacitor=False):
    """16x16 crisp control monitor positioned cleanly below the lower brass band (y=4..15)."""
    img = t_plate()
    d = ImageDraw.Draw(img)
    accent = VIOLET if capacitor else CYAN
    accent_hi = VIOLET_L if capacitor else CYAN_L
    lamp2 = AMBER if capacitor else VIOLET
    d.rectangle((1, 4, 14, 10), fill=S_RECESS + (255,), outline=S_STEEL + (255,))
    d.rectangle((2, 5, 13, 9), fill=(10, 13, 18, 255))
    # glowing gauge dot + 2 telemetry lines
    d.rectangle((3, 6, 5, 8), fill=accent + (255,))
    d.point((4, 7), fill=accent_hi + (255,))
    d.line((7, 6, 12, 6), fill=accent_hi + (255,))
    d.line((7, 8, 11, 8), fill=accent + (255,))
    # 3 LEDs + key row
    for i, c in enumerate((accent, lamp2, GREEN)):
        d.rectangle((2 + i * 4, 12, 4 + i * 4, 12), fill=c + (255,))
    for i in range(5):
        d.point((2 + i * 3, 14), fill=S_STEEL + (255,))
        d.point((3 + i * 3, 14), fill=S_TRIM + (255,))
    return img


def t_port(capacitor=False):
    """16x16 flat recessed power bus socket centered below the lower brass band (y=5..14)."""
    img = t_plate()
    d = ImageDraw.Draw(img)
    glow_c = VIOLET if capacitor else CYAN
    glow_hi = VIOLET_L if capacitor else CYAN_L
    d.rectangle((3, 5, 12, 14), fill=S_RECESS + (255,), outline=S_STEEL + (255,))
    d.rectangle((4, 6, 11, 13), outline=S_DARK + (255,))
    d.rectangle((5, 7, 10, 12), fill=shade(glow_c, 0.70) + (255,))
    d.rectangle((6, 8, 9, 11), fill=glow_c + (255,))
    d.rectangle((7, 9, 8, 10), fill=glow_hi + (255,))
    return img


def t_pad(color, hi):
    """16x16 dark-framed glowing roof louver pad with 3 crisp glowing horizontal bars."""
    img = _bevel_16(S_DARK, "pad16", rivets=False)
    d = ImageDraw.Draw(img)
    d.rectangle((2, 2, T - 3, T - 3), fill=S_RECESS + (255,))
    for y in (3, 7, 11):
        d.rectangle((3, y, T - 4, y + 1), fill=color + (255,))
        d.line((4, y, T - 5, y), fill=hi + (255,))
    return img


def make_structure_atlas():
    """64x128 (4x8 tiles of crisp 16x16). Indices match Quads.java constants 0..31."""
    tiles = [
        # Row 0 (0..3)
        t_plate(),
        _bevel_16(S_PLATE, "platetrim16", rivets=True),
        _grain(S_DARK, "dark16", delta=3),
        _bevel_16(S_TRIM, "trim16", rivets=False),
        # Row 1 (4..7)
        t_plinth_side(),
        t_vent_sq(),
        t_truss(),
        t_band(),
        # Row 2 (8..11)
        t_pillar_face(),
        _bevel_16(S_PLATE, "pillarend16", rivets=True, inset_color=S_BRASS),
        t_coil_h(4),
        t_coil_h(4).rotate(90),
        # Row 3 (12..15)
        t_pipe(),
        t_glass_clear(),
        _grain((192, 140, 54), "famber16", delta=4, streak_x=True),
        _grain((62, 198, 218), "fcyan16", delta=4, streak_x=True),
        # Row 4 (16..19)
        t_console(False),
        t_console(True),
        t_port(False),
        t_port(True),
        # Row 5 (20..23)
        t_glow(CYAN, CYAN_L, "gcyan16"),
        t_glow(VIOLET, VIOLET_L, "gviolet16"),
        t_glow(AMBER, AMBER_L, "gamber16"),
        _grain(OFF, "goff16", delta=3),
        # Row 6 (24..27)
        t_vent_slats(),
        t_upper_truss_side(),
        t_trim_h(),
        _bevel_16(S_STEEL, "steel16", rivets=False),
        # Row 7 (28..31)
        t_pad(CYAN, CYAN_L),
        t_pad(VIOLET, VIOLET_L),
        t_trim_v(),
        t_pillar_mid(),
    ]
    atlas = Image.new("RGBA", (T * 4, T * 8))
    for idx, tile in enumerate(tiles):
        atlas.paste(tile, ((idx % 4) * T, (idx // 4) * T))
    save(atlas, "textures", "entity", "structure.png")
    save(atlas, "textures", "block", "structure_atlas.png")


# ==============================================================================
# 4b. CAPACITOR MATRIX ATLAS (64x128, 4x8 grid of crisp 16x16 cold-containment tiles)
# ==============================================================================

C_RECESS = (18, 20, 30)
C_DARK = (26, 30, 40)
C_PLATE = (62, 68, 80)
C_TRIM = (96, 108, 126)
C_STEEL = (134, 146, 166)
C_VIOLET_D = (88, 48, 148)
C_VIOLET = (164, 96, 255)
C_VIOLET_HI = (224, 192, 255)
C_CYAN_D = (28, 118, 152)
C_CYAN = (64, 210, 240)
C_CYAN_HI = (196, 246, 255)


def t_cap_plate():
    """Cool-slate subtle full-block containment armor plating."""
    img = _grain(C_PLATE, "cplate16", delta=3)
    px = img.load()
    for i in range(T):
        px[i, 0] = shade(C_PLATE, 0.84) + (255,)
        px[0, i] = shade(C_PLATE, 0.84) + (255,)
        px[i, 1] = shade(C_PLATE, 1.08) + (255,)
        px[1, i] = shade(C_PLATE, 1.08) + (255,)
    for rx, ry in ((2, 2), (T - 3, 2), (2, T - 3), (T - 3, T - 3)):
        px[rx, ry] = shade(C_PLATE, 0.78) + (255,)
    return img


def t_cap_plinth_side():
    """Flush armored steel lower plinth: steel lip, ribbed insulator bay, violet conduit with titanium clamps."""
    img = Image.new("RGBA", (T, T), C_RECESS + (255,))
    px = img.load()
    d = ImageDraw.Draw(img)
    # Ribbed insulator vertical fins in y=2..8
    for x in range(1, T - 1):
        if x % 3 == 0:
            d.line((x, 2, x, 8), fill=C_TRIM + (255,))
        elif x % 3 == 1:
            d.line((x, 2, x, 8), fill=C_DARK + (255,))
    # Side posts
    d.line((0, 2, 0, 8), fill=C_TRIM + (255,))
    d.line((T - 1, 2, T - 1, 8), fill=C_TRIM + (255,))
    # Upper lip (y=0..1)
    for x in range(T):
        px[x, 0] = C_DARK + (255,)
        px[x, 1] = C_STEEL + (255,)
    # Horizontal violet-cored energy conduit (y=9..13) with titanium clamps at x=3..4 and x=11..12
    c_rows = (C_VIOLET_D, C_VIOLET_HI, C_VIOLET, C_VIOLET, C_VIOLET_D)
    for y in range(9, 14):
        col = c_rows[y - 9]
        for x in range(T):
            px[x, y] = col + (255,)
    for bx in (3, 11):
        d.line((bx - 1, 9, bx - 1, 13), fill=C_RECESS + (255,))
        d.rectangle((bx, 9, bx + 1, 13), fill=C_TRIM + (255,))
        d.line((bx, 9, bx + 1, 9), fill=C_STEEL + (255,))
        d.line((bx, 13, bx + 1, 13), fill=C_DARK + (255,))
    # Bottom curb (y=14..15)
    for x in range(T):
        px[x, 14] = C_TRIM + (255,)
        px[x, 15] = C_DARK + (255,)
    return img


def t_cap_upper_side():
    """Flush armored upper insulator cap: titanium chords, ribbed fins, horizontal violet-cyan busbar."""
    img = Image.new("RGBA", (T, T), C_RECESS + (255,))
    px = img.load()
    d = ImageDraw.Draw(img)
    # Ribbed steel fins behind busbar
    for x in range(2, T - 2, 2):
        d.line((x, 2, x, 13), fill=C_DARK + (255,))
        d.line((x + 1, 2, x + 1, 13), fill=shade(C_TRIM, 0.72) + (255,))
    # Side posts
    d.line((0, 2, 0, 13), fill=C_TRIM + (255,))
    d.line((T - 1, 2, T - 1, 13), fill=C_TRIM + (255,))
    # Horizontal violet-cyan busbar in y=6..9 with titanium clamps
    for x in range(T):
        px[x, 6] = C_VIOLET_D + (255,)
        px[x, 7] = C_CYAN_HI + (255,)
        px[x, 8] = C_VIOLET + (255,)
        px[x, 9] = C_VIOLET_D + (255,)
    for bx in (3, 11):
        d.line((bx - 1, 5, bx - 1, 10), fill=C_RECESS + (255,))
        d.rectangle((bx, 5, bx + 1, 10), fill=C_TRIM + (255,))
        d.line((bx, 5, bx + 1, 5), fill=C_STEEL + (255,))
        d.line((bx, 10, bx + 1, 10), fill=C_DARK + (255,))
    # Top and bottom chords
    for x in range(T):
        px[x, 0] = C_STEEL + (255,)
        px[x, 1] = C_TRIM + (255,)
        px[x, 14] = C_TRIM + (255,)
        px[x, 15] = C_DARK + (255,)
    return img


def t_cap_vent_sq():
    """Central crystal-hub socket grate with violet inner trim."""
    img = _bevel_16(C_PLATE, "cventsq16", rivets=True, inset_color=C_VIOLET_D)
    d = ImageDraw.Draw(img)
    d.rectangle((3, 3, T - 4, T - 4), fill=C_RECESS + (255,))
    for k in (5, 8, 11):
        d.line((k, 4, k, T - 5), fill=C_STEEL + (255,))
        d.line((4, k, T - 5, k), fill=C_STEEL + (255,))
    d.rectangle((6, 6, 9, 9), fill=C_VIOLET_D + (255,), outline=C_CYAN + (255,))
    return img


def t_cap_band():
    """Cool brushed titanium-steel girder band with cyan-violet pinstripe and rivets."""
    img = _grain(C_TRIM, "cband16", delta=3, streak_x=True)
    px = img.load()
    rows = (0.52, 1.32, 1.18, 1.04, 1.0, 1.0, 1.0, 1.0, 0.96, 0.92, 0.88, 0.82, 0.74, 0.62, 0.50, 0.42)
    for y in range(T):
        for x in range(T):
            px[x, y] = shade(px[x, y], rows[y]) + (255,)
    # Glowing cyan-violet pinstripe along y=6..7
    for x in range(T):
        px[x, 6] = C_VIOLET_D + (255,)
        px[x, 7] = (C_CYAN if (x // 4) % 2 == 0 else C_VIOLET) + (255,)
    for rx in (2, 6, 10, 14):
        px[rx, 10] = C_DARK + (255,)
        px[rx, 9] = C_STEEL + (255,)
    return img


def t_cap_pillar_face():
    """Ribbed dark-steel insulator corner column with recessed vertical violet energy conduit."""
    img = _grain(C_PLATE, "cpface16", delta=3, streak_x=False)
    px = img.load()
    for y in range(T):
        for x in range(T):
            if x == 0 or x == T - 1:
                px[x, y] = C_DARK + (255,)
            elif x < 5:
                px[x, y] = shade(C_TRIM, 1.18 if x == 1 else (0.76 if x == 4 else 0.96)) + (255,)
            elif x >= 11:
                px[x, y] = shade(C_TRIM, 0.82 if x == 14 else (0.76 if x == 11 else 0.96)) + (255,)
            elif x == 5 or x == 10:
                px[x, y] = C_RECESS + (255,)
            elif x == 6 or x == 9:
                px[x, y] = C_VIOLET_D + (255,)
            elif x == 7:
                px[x, y] = C_VIOLET_HI + (255,)
            else:
                px[x, y] = C_VIOLET + (255,)
        # Horizontal titanium clamp bars
        if y in (7, 8):
            for x in range(2, T - 2):
                px[x, y] = (C_STEEL if y == 7 else C_DARK) + (255,)
    return img


def t_cap_pillar_mid():
    """Mid-height titanium collar with glowing cyan-violet horizontal slit."""
    img = t_cap_pillar_face()
    px = img.load()
    for y in range(3, 13):
        for x in range(T):
            if x == 0 or x == T - 1:
                c = C_DARK
            elif y in (3, 10):
                c = C_STEEL
            elif y in (4, 11):
                c = C_TRIM
            elif y in (5, 12):
                c = shade(C_TRIM, 0.62)
            elif y == 6 or y == 9:
                c = C_RECESS
            elif y == 7:
                c = C_CYAN_HI if 2 <= x <= T - 3 else C_CYAN_D
            else:
                c = C_VIOLET if 2 <= x <= T - 3 else C_VIOLET_D
            px[x, y] = c + (255,)
    return img


def t_cap_cell_h():
    """Dark titanium containment bands with glowing violet slits (4 rings per tile)."""
    img = _grain(C_DARK, "ccellh16", delta=3, streak_x=True)
    px = img.load()
    for y in range(T):
        m = y % 4
        for x in range(T):
            if m == 0:
                px[x, y] = C_STEEL + (255,)
            elif m == 1:
                px[x, y] = C_TRIM + (255,)
            elif m == 2:
                px[x, y] = C_VIOLET + (255,)
            else:
                px[x, y] = C_RECESS + (255,)
    return img


def t_cap_pipe():
    """Titanium-jacketed violet energy conduit with silver clamp rings."""
    img = _grain(C_TRIM, "cpipe16", delta=3, streak_x=True)
    px = img.load()
    for y in range(T):
        u = y / float(T - 1)
        f = 0.55 + 0.78 * math.sin(u * math.pi)
        for x in range(T):
            if 6 <= y <= 9:
                c = C_VIOLET_HI if y == 7 else (C_CYAN if y == 8 else C_VIOLET_D)
                px[x, y] = c + (255,)
            else:
                px[x, y] = shade(px[x, y], f) + (255,)
    d = ImageDraw.Draw(img)
    for bx in (3, 11):
        d.rectangle((bx, 0, bx + 1, T - 1), fill=C_STEEL + (255,))
        d.line((bx - 1, 0, bx - 1, T - 1), fill=C_RECESS + (255,))
        d.line((bx, 0, bx, T - 1), fill=shade(C_STEEL, 1.18) + (255,))
        d.line((bx + 1, 0, bx + 1, T - 1), fill=C_DARK + (255,))
    return img


def t_cap_glass():
    """Borderless subtle violet-cyan tinted clear containment glass with crisp glint."""
    img = Image.new("RGBA", (T, T), (140, 175, 248, 12))
    px = img.load()
    for k in range(3, 8):
        px[k, 10 - k] = (232, 224, 255, 42)
    for k in range(9, 13):
        px[k, 21 - k] = (204, 246, 255, 32)
    return img


def t_cap_console():
    """Crisp capacitor monitor positioned cleanly below the lower titanium band (y=4..15) on cool slate."""
    img = t_cap_plate()
    d = ImageDraw.Draw(img)
    d.rectangle((1, 4, 14, 10), fill=C_RECESS + (255,), outline=C_STEEL + (255,))
    d.rectangle((2, 5, 13, 9), fill=(10, 12, 22, 255))
    d.rectangle((3, 6, 5, 8), fill=C_VIOLET + (255,))
    d.point((4, 7), fill=C_VIOLET_HI + (255,))
    d.line((7, 6, 12, 6), fill=C_CYAN_HI + (255,))
    d.line((7, 8, 11, 8), fill=C_VIOLET + (255,))
    for i, c in enumerate((C_VIOLET, C_CYAN, GREEN)):
        d.rectangle((2 + i * 4, 12, 4 + i * 4, 12), fill=c + (255,))
    for i in range(5):
        d.point((2 + i * 3, 14), fill=C_STEEL + (255,))
        d.point((3 + i * 3, 14), fill=C_TRIM + (255,))
    return img


def t_cap_port():
    """Flat recessed violet capacitor bus socket centered below the lower band (y=5..14) on cool slate."""
    img = t_cap_plate()
    d = ImageDraw.Draw(img)
    d.rectangle((3, 5, 12, 14), fill=C_RECESS + (255,), outline=C_STEEL + (255,))
    d.rectangle((4, 6, 11, 13), outline=C_DARK + (255,))
    d.rectangle((5, 7, 10, 12), fill=C_VIOLET_D + (255,))
    d.rectangle((6, 8, 9, 11), fill=C_VIOLET + (255,))
    d.rectangle((7, 9, 8, 10), fill=C_VIOLET_HI + (255,))
    return img


def t_cap_trim_h():
    img = _grain(C_TRIM, "ctrimh16", delta=3, streak_x=True)
    px = img.load()
    for y in range(T):
        f = 1.0 + 0.06 * math.cos(2 * math.pi * y / T)
        for x in range(T):
            px[x, y] = shade(px[x, y], f) + (255,)
    return img


def t_cap_trim_v():
    img = _grain(C_TRIM, "ctrimv16", delta=3, streak_x=False)
    px = img.load()
    for x in range(T):
        f = 1.0 + 0.06 * math.cos(2 * math.pi * x / T)
        for y in range(T):
            px[x, y] = shade(px[x, y], f) + (255,)
    return img


def make_capacitor_atlas():
    """64x128 (4x8 tiles of crisp 16x16) for the cold-containment Capacitor Matrix."""
    tiles = [
        # Row 0 (0..3)
        t_cap_plate(),
        _bevel_16(C_PLATE, "cplatetrim16", rivets=True),
        _grain(C_DARK, "cdark16", delta=3),
        _bevel_16(C_TRIM, "ctrim16", rivets=False),
        # Row 1 (4..7)
        t_cap_plinth_side(),
        t_cap_vent_sq(),
        t_truss(),
        t_cap_band(),
        # Row 2 (8..11)
        t_cap_pillar_face(),
        _bevel_16(C_PLATE, "cpillarend16", rivets=True, inset_color=C_CYAN),
        t_cap_cell_h(),
        t_cap_cell_h().rotate(90),
        # Row 3 (12..15)
        t_cap_pipe(),
        t_cap_glass(),
        _grain(C_VIOLET, "cfviolet16", delta=4, streak_x=True),
        _grain(C_CYAN, "cfcyan16", delta=4, streak_x=True),
        # Row 4 (16..19)
        t_cap_console(),
        t_cap_console(),
        t_cap_port(),
        t_cap_port(),
        # Row 5 (20..23)
        t_glow(C_CYAN, C_CYAN_HI, "cgcyan16"),
        t_glow(C_VIOLET, C_VIOLET_HI, "cgviolet16"),
        t_glow(AMBER, AMBER_L, "cgamber16"),
        _grain(C_DARK, "cgoff16", delta=3),
        # Row 6 (24..27)
        t_vent_slats(),
        t_cap_upper_side(),
        t_cap_trim_h(),
        _bevel_16(C_STEEL, "csteel16", rivets=False),
        # Row 7 (28..31)
        t_pad(C_CYAN, C_CYAN_HI),
        t_pad(C_VIOLET, C_VIOLET_HI),
        t_cap_trim_v(),
        t_cap_pillar_mid(),
    ]
    atlas = Image.new("RGBA", (T * 4, T * 8))
    for idx, tile in enumerate(tiles):
        atlas.paste(tile, ((idx % 4) * T, (idx // 4) * T))
    save(atlas, "textures", "entity", "capacitor.png")
    save(atlas, "textures", "block", "capacitor_atlas.png")


# ==============================================================================
# 4c. SUBSTATION ATLAS (64x128, 4x8 grid of crisp 16x16 Industrial Transformer Yard tiles)
# ==============================================================================

S_PLATE = (60, 62, 66)
S_DARK = (32, 34, 38)
S_RECESS = (18, 20, 24)
S_TRIM = (88, 92, 98)
S_STEEL = (128, 134, 142)
S_AMBER = (218, 152, 34)
S_AMBER_HI = (248, 208, 92)
S_AMBER_D = (138, 90, 18)
S_TEAL = (24, 186, 196)
S_TEAL_HI = (146, 242, 246)
S_TEAL_D = (14, 108, 120)
S_CERAMIC = (214, 212, 202)
S_CERAMIC_SH = (148, 146, 138)


def tex_substation_controller_16():
    img = tex_casing_16()
    d = ImageDraw.Draw(img)
    d.rectangle((2, 1, 13, 2), fill=S_AMBER + (255,))
    for hx in range(2, 14, 4):
        d.line((hx, 1, hx + 1, 2), fill=S_DARK + (255,))
    d.rectangle((2, 4, 13, 9), fill=BLACK + (255,), outline=S_TRIM + (255,))
    d.line((4, 5, 11, 5), fill=S_TEAL_HI + (255,))
    d.line((4, 7, 10, 7), fill=S_AMBER_HI + (255,))
    d.point((3, 11), fill=S_AMBER + (255,))
    d.point((5, 11), fill=S_TEAL + (255,))
    d.point((7, 11), fill=GREEN + (255,))
    for i in range(4):
        d.rectangle((3 + i * 3, 13, 4 + i * 3, 14), fill=S_STEEL + (255,))
    return img


def t_sub_plate():
    img = _grain(S_PLATE, "splate16", delta=3)
    px = img.load()
    for i in range(T):
        px[i, 0] = shade(S_PLATE, 0.78) + (255,)
        px[0, i] = shade(S_PLATE, 0.78) + (255,)
        px[i, 1] = shade(S_PLATE, 1.10) + (255,)
        px[1, i] = shade(S_PLATE, 1.10) + (255,)
    for rx, ry in ((2, 2), (T - 3, 2), (2, T - 3), (T - 3, T - 3)):
        px[rx, ry] = shade(S_PLATE, 0.70) + (255,)
    return img


def t_sub_band():
    """High-voltage amber/gold busbar band with crisp charcoal hazard chevrons."""
    img = _grain(S_AMBER, "sband16", delta=4, streak_x=True)
    px = img.load()
    for y in range(T):
        for x in range(T):
            if y in (0, T - 1):
                px[x, y] = S_RECESS + (255,)
            elif y in (1, T - 2):
                px[x, y] = shade(S_TRIM, 0.75) + (255,)
            elif 4 <= y <= 11 and ((x + y) // 4) % 2 == 0:
                px[x, y] = S_DARK + (255,)
            elif y == 2:
                px[x, y] = S_AMBER_HI + (255,)
    return img


def t_sub_plinth():
    """Heavy dark-steel base curb with amber HV warning stripe."""
    img = _grain(S_DARK, "splinth16", delta=3, streak_x=True)
    d = ImageDraw.Draw(img)
    d.line((0, 0, T - 1, 0), fill=S_TRIM + (255,))
    d.rectangle((0, 2, T - 1, 4), fill=S_AMBER + (255,))
    for hx in range(0, T, 4):
        d.line((hx, 2, hx + 1, 4), fill=S_DARK + (255,))
    d.line((0, T - 1, T - 1, T - 1), fill=S_RECESS + (255,))
    return img


def t_sub_ceramic_h():
    """Stacked ribbed porcelain ceramic insulator discs (4 discs per tile)."""
    img = Image.new("RGBA", (T, T))
    px = img.load()
    for y in range(T):
        m = y % 4
        for x in range(T):
            f = 0.82 + 0.24 * math.sin(math.pi * x / (T - 1))
            if m == 0:
                c = shade(S_CERAMIC, 1.06 * f)
            elif m == 1:
                c = shade(S_CERAMIC, 0.94 * f)
            elif m == 2:
                c = shade(S_CERAMIC_SH, 0.86 * f)
            else:
                c = S_RECESS
            px[x, y] = tuple(min(255, v) for v in c) + (255,)
    return img


def t_sub_pipe():
    """Amber/gold copper-sheathed HV busbar conduit with dark steel clamp collars."""
    img = _grain(S_AMBER, "spipe16", delta=3, streak_x=True)
    px = img.load()
    for y in range(T):
        u = y / float(T - 1)
        f = 0.62 + 0.62 * math.sin(u * math.pi)
        for x in range(T):
            if y in (6, 7):
                px[x, y] = S_AMBER_HI + (255,)
            else:
                px[x, y] = shade(px[x, y], f) + (255,)
    d = ImageDraw.Draw(img)
    for bx in (3, 11):
        d.rectangle((bx, 0, bx + 1, T - 1), fill=S_TRIM + (255,))
        d.line((bx - 1, 0, bx - 1, T - 1), fill=S_RECESS + (255,))
    return img


def t_sub_console():
    """Industrial transformer yard control console with amber header and teal meter."""
    img = t_sub_plate()
    d = ImageDraw.Draw(img)
    d.rectangle((1, 2, 14, 3), fill=S_AMBER + (255,))
    for hx in range(2, 14, 4):
        d.point((hx, 2), fill=S_DARK + (255,))
        d.point((hx + 1, 3), fill=S_DARK + (255,))
    d.rectangle((1, 5, 14, 11), fill=S_RECESS + (255,), outline=S_STEEL + (255,))
    d.rectangle((2, 6, 13, 10), fill=(12, 18, 22, 255))
    d.rectangle((3, 7, 6, 9), fill=S_TEAL + (255,))
    d.point((4, 8), fill=S_TEAL_HI + (255,))
    d.line((8, 7, 12, 7), fill=S_AMBER_HI + (255,))
    d.line((8, 9, 11, 9), fill=S_TEAL_HI + (255,))
    for i, c in enumerate((S_AMBER, S_TEAL, GREEN)):
        d.rectangle((2 + i * 4, 13, 4 + i * 4, 13), fill=c + (255,))
    return img


def t_sub_port():
    """Heavy HV amber/gold bus output socket."""
    img = t_sub_plate()
    d = ImageDraw.Draw(img)
    d.rectangle((2, 2, 13, 13), fill=S_RECESS + (255,), outline=S_AMBER + (255,))
    d.rectangle((3, 3, 12, 12), outline=S_DARK + (255,))
    d.rectangle((4, 4, 11, 11), fill=S_AMBER_D + (255,))
    d.rectangle((5, 5, 10, 10), fill=S_TEAL_D + (255,))
    d.rectangle((6, 6, 9, 9), fill=S_TEAL + (255,))
    d.rectangle((7, 7, 8, 8), fill=S_TEAL_HI + (255,))
    return img


def t_sub_glass():
    """Subtle teal-tinted industrial window glass."""
    img = Image.new("RGBA", (T, T), (120, 218, 224, 14))
    px = img.load()
    for k in range(3, 8):
        px[k, 10 - k] = (200, 250, 252, 42)
    for k in range(9, 13):
        px[k, 21 - k] = (180, 244, 246, 30)
    return img


def t_sub_trim_h():
    img = _grain(S_TRIM, "strimh16", delta=3, streak_x=True)
    px = img.load()
    for y in range(T):
        f = 1.0 + 0.06 * math.cos(2 * math.pi * y / T)
        for x in range(T):
            px[x, y] = shade(px[x, y], f) + (255,)
    return img


def t_sub_trim_v():
    img = _grain(S_TRIM, "strimv16", delta=3, streak_x=False)
    px = img.load()
    for x in range(T):
        f = 1.0 + 0.06 * math.cos(2 * math.pi * x / T)
        for y in range(T):
            px[x, y] = shade(px[x, y], f) + (255,)
    return img


def make_substation_atlas():
    """64x128 (4x8 tiles of crisp 16x16) for the Industrial Transformer Yard Substation."""
    tiles = [
        # Row 0 (0..3)
        t_sub_plate(),
        _bevel_16(S_PLATE, "splatetrim16", rivets=True),
        _grain(S_DARK, "sdark16", delta=3),
        _bevel_16(S_TRIM, "strim16", rivets=False),
        # Row 1 (4..7)
        t_sub_plinth(),
        _bevel_16(S_PLATE, "sventsq16", rivets=True, inset_color=S_AMBER_D),
        t_truss(),
        t_sub_band(),
        # Row 2 (8..11)
        t_sub_trim_v(),
        _bevel_16(S_PLATE, "spillarend16", rivets=True, inset_color=S_AMBER),
        t_sub_ceramic_h(),
        t_sub_ceramic_h().rotate(90),
        # Row 3 (12..15)
        t_sub_pipe(),
        t_sub_glass(),
        _grain(S_AMBER, "sfamber16", delta=4, streak_x=True),
        _grain(S_TEAL, "sfteal16", delta=4, streak_x=True),
        # Row 4 (16..19)
        t_sub_console(),
        t_sub_console(),
        t_sub_port(),
        t_sub_port(),
        # Row 5 (20..23)
        t_glow(S_TEAL, S_TEAL_HI, "sgteal16"),
        t_glow(S_AMBER, S_AMBER_HI, "sgamber16"),
        t_glow(S_AMBER, S_AMBER_HI, "sgamber2_16"),
        _grain(S_DARK, "sgoff16", delta=3),
        # Row 6 (24..27)
        t_vent_slats(),
        t_sub_plinth(),
        t_sub_trim_h(),
        _bevel_16(S_STEEL, "ssteel16", rivets=False),
        # Row 7 (28..31)
        t_pad(S_TEAL, S_TEAL_HI),
        t_pad(S_AMBER, S_AMBER_HI),
        t_sub_trim_v(),
        t_sub_band(),
    ]
    atlas = Image.new("RGBA", (T * 4, T * 8))
    for idx, tile in enumerate(tiles):
        atlas.paste(tile, ((idx % 4) * T, (idx // 4) * T))
    save(atlas, "textures", "entity", "substation.png")
    save(atlas, "textures", "block", "substation_atlas.png")


# ==============================================================================
# 5. MAIN GENERATION
# ==============================================================================

def clean_stale_block_textures(keep):
    block_dir = ASSETS / "textures" / "block"
    if not block_dir.exists():
        return
    for png in block_dir.glob("*.png"):
        if png.name not in keep:
            png.unlink()


def main():
    # --- Block textures (standard 16x16x16 cubes + 3D machine/pylon atlases) ---
    # Ores (astrite_ore, resonite_ore, voltite_ore, heliox_ore) are owned by Barely Core MaterialAssets (./gradlew generateMaterials).
    block_textures = {
        "reactor_casing.png": tex_casing_16(),
        "arc_glass.png": tex_glass_16(),
        "coil_core.png": tex_coil_core_side_16(),
        "coil_core_top.png": tex_coil_core_top_16(),
        "stabilizer_frame.png": tex_stabilizer_frame_16(),
        "matrix_bus.png": tex_matrix_bus_side_16(),
        "matrix_bus_top.png": tex_matrix_bus_top_16(),
        "reactor_controller.png": tex_controller_16(False),
        "capacitor_controller.png": tex_controller_16(True),
        "substation_controller.png": tex_substation_controller_16(),
    }
    for fname, img in block_textures.items():
        save(img, "textures", "block", fname)

    expected = set(block_textures.keys())
    expected.update({
        "astrite_ore.png", "resonite_ore.png", "voltite_ore.png", "heliox_ore.png",
        "deepslate_astrite_ore.png", "deepslate_resonite_ore.png", "deepslate_voltite_ore.png", "deepslate_heliox_ore.png",
    })
    expected.add("structure_atlas.png")
    expected.add("capacitor_atlas.png")
    expected.add("substation_atlas.png")

    # Bake 3D machines (shared atlas per machine for idle + lit)
    for machine in ("arc_pulverizer", "resonance_refiner", "arc_infuser"):
        atlas, baked = kit.bake({machine: MODELS_3D[machine](), machine + "_lit": MODELS_3D[machine + "_lit"]()})
        save(atlas, "textures", "block", f"{machine}.png")
        expected.add(f"{machine}.png")
        tex = f"{MOD}:block/{machine}"
        for model_name, elements in baked.items():
            write(ASSETS / f"models/block/{model_name}.json",
                  {"parent": "minecraft:block/block", "textures": {"atlas": tex, "particle": tex}, "elements": elements})
        write(ASSETS / f"blockstates/{machine}.json", {"variants": {
            f"facing={f},lit={l}": {"model": f"{MOD}:block/{machine}{'_lit' if l == 'true' else ''}", **turn}
            for f, turn in FACING.items() for l in ("false", "true")
        }})
        write(ASSETS / f"items/{machine}.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:block/{machine}"}})

    # Bake 3D loose pylon parts (shared atlas across base, mast, crown)
    pylon_atlas, pylon_baked = kit.bake({k: MODELS_3D[k]() for k in ("pylon_base", "pylon_mast", "pylon_crown")})
    save(pylon_atlas, "textures", "block", "pylon_parts.png")
    expected.add("pylon_parts.png")
    pylon_tex = f"{MOD}:block/pylon_parts"
    for name, elements in pylon_baked.items():
        write(ASSETS / f"models/block/{name}.json",
              {"parent": "minecraft:block/block", "textures": {"atlas": pylon_tex, "particle": pylon_tex}, "elements": elements})
        write(ASSETS / f"blockstates/{name}.json", {"variants": {
            "formed=false": {"model": f"{MOD}:block/{name}"},
            "formed=true": {"model": f"{MOD}:block/{name}"},
        }})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:block/{name}"}})

    clean_stale_block_textures(expected)

    # Standard 16x16x16 cube models & blockstates (ores owned by Barely Core MaterialAssets)
    for name in ("reactor_casing", "stabilizer_frame"):
        write(ASSETS / f"models/block/{name}.json",
              {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD}:block/{name}"}})
    write(ASSETS / "models/block/arc_glass.json",
          {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent", "textures": {"all": f"{MOD}:block/arc_glass"}})
    write(ASSETS / "models/block/coil_core.json",
          {"parent": "minecraft:block/cube_column", "textures": {"end": f"{MOD}:block/coil_core_top", "side": f"{MOD}:block/coil_core"}})
    write(ASSETS / "models/block/matrix_bus.json",
          {"parent": "minecraft:block/cube_column", "textures": {"end": f"{MOD}:block/matrix_bus_top", "side": f"{MOD}:block/matrix_bus"}})
    for name in ("reactor_controller", "capacitor_controller", "substation_controller"):
        write(ASSETS / f"models/block/{name}.json", {
            "parent": "minecraft:block/orientable",
            "textures": {
                "front": f"{MOD}:block/{name}",
                "side": f"{MOD}:block/reactor_casing",
                "top": f"{MOD}:block/reactor_casing",
            },
        })
        write(ASSETS / f"blockstates/{name}.json", {"variants": {
            f"facing={f},formed={fm}": {"model": f"{MOD}:block/{name}", **turn}
            for f, turn in FACING.items() for fm in ("false", "true")
        }})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:block/{name}"}})

    for name in ("reactor_casing", "arc_glass", "coil_core", "stabilizer_frame", "matrix_bus"):
        write(ASSETS / f"blockstates/{name}.json", {"variants": {
            "formed=false": {"model": f"{MOD}:block/{name}"},
            "formed=true": {"model": f"{MOD}:block/{name}"},
        }})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:block/{name}"}})

    # --- Formed multiblock & pylon atlases ---
    make_structure_atlas()
    make_capacitor_atlas()
    make_substation_atlas()

    # --- Crisp 32x32 item icons & guide book ---
    # Dusts/crystals are owned by Barely Core MaterialAssets; fuel rods and slag are PixelLab-authored PNGs (preserved).
    items = {
        "pylon_linker": icon_linker(),
        "guide_book": icon_guide_book(),
    }
    pixellab_items = ("empty_arc_fuel_rod", "charged_arc_fuel_rod", "depleted_resonance_slag")
    for name, img in items.items():
        save(img, "textures", "item", f"{name}.png")
    for name in (*items.keys(), *pixellab_items):
        parent = "minecraft:item/handheld" if name == "pylon_linker" else "minecraft:item/generated"
        write(ASSETS / f"models/item/{name}.json", {"parent": parent, "textures": {"layer0": f"{MOD}:item/{name}"}})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}})

    print(f"Generated {len(block_textures) + 3} block textures, {len(MODELS_3D)} 3D models, {len(items)} items ({len(pixellab_items)} PixelLab preserved), and structure.png")


if __name__ == "__main__":
    main()
