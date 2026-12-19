"""Finds boxes whose faces lie in the same plane, face the same way, and overlap (z-fighting check).

Run: python scripts/check_zfight.py
"""
import itertools
import sys

import make_assets as ma


def faces(box):
    lo, hi = box["from"], box["to"]
    for axis in range(3):
        yield axis, +1, hi[axis]
        yield axis, -1, lo[axis]


def clash(a, b):
    for axis, sign, plane in faces(a):
        for axis2, sign2, plane2 in faces(b):
            if axis != axis2 or sign != sign2 or abs(plane - plane2) > 1e-6:
                continue
            overlap = 1.0
            for other in range(3):
                if other == axis:
                    continue
                low = max(a["from"][other], b["from"][other])
                high = min(a["to"][other], b["to"][other])
                if high - low <= 1e-6:
                    overlap = 0.0
                    break
                overlap *= high - low
            if overlap > 1e-6:
                return axis, sign, plane, overlap
    return None


def main():
    bad = 0
    for name, build in ma.MODELS_3D.items():
        boxes = [b for b in build() if not b.get("rotate")]
        found = []
        for a, b in itertools.combinations(boxes, 2):
            hit = clash(a, b)
            if hit:
                found.append((a, b, hit))
        print(f"{name}: {len(boxes)} boxes, {len(found)} overlapping coplanar faces")
        for a, b, (axis, sign, plane, area) in found[:12]:
            print(f"  {'xyz'[axis]}{'+' if sign > 0 else '-'} at {plane}: {a['material']} {a['from']}-{a['to']} vs {b['material']} {b['from']}-{b['to']} ({area:.2f})")
        bad += len(found)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
