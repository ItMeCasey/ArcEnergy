package com.itmecasey.arc_energy.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.List;

/**
 * Draws a formed reactor or capacitor as one machine fitted to its size: plinth, corner pillars, unbroken brass bands, one window
 * per face, one coil assembly on the roof and the core inside. It replaces the look of every part block, which are invisible.
 */
final class StructureDraw {
    /** What the drawing needs, with every coordinate relative to the box's min corner. */
    record Shape(int w, int h, int d, int[] windows, List<BlockPos> buses, BlockPos controller, boolean running, boolean overheated) {
    }

    private static final double WALL = 0.2;
    private static final double PILLAR = 0.85;

    private StructureDraw() {
    }

    static void draw(Quads q, Shape s, float time) {
        double w = s.w();
        double h = s.h();
        double d = s.d();
        double top = h - 0.4;
        int glow = s.running() ? 0 : 1;

        // plinth and feet
        q.box(0, 0, 0, w, 0.55, d, Quads.FOOT, 2);
        q.box(0.1, 0.55, 0.1, w - 0.1, 0.8, d - 0.1, Quads.DARK, 0);

        // body: walls with the windows cut out, and the dark inside you see through them
        wall(q, s, Direction.NORTH, WALL, 0.8, top);
        wall(q, s, Direction.SOUTH, WALL, 0.8, top);
        wall(q, s, Direction.WEST, WALL, 0.8, top);
        wall(q, s, Direction.EAST, WALL, 0.8, top);
        // only the floor and the ceiling: a closed box of dark faces would sit right behind every window
        q.side(4, WALL, 0.8, WALL, w - WALL, 0.81, d - WALL, Quads.DARK, 2);
        q.side(5, WALL, top - 0.01, WALL, w - WALL, top, d - WALL, Quads.DARK, 2);

        // corner pillars with a copper inlay
        for (int cx = 0; cx < 2; cx++) {
            for (int cz = 0; cz < 2; cz++) {
                double x0 = cx == 0 ? 0 : w - PILLAR;
                double z0 = cz == 0 ? 0 : d - PILLAR;
                q.box(x0, 0.55, z0, x0 + PILLAR, top, z0 + PILLAR, Quads.PILLAR, 2);
                double mx = x0 + PILLAR / 2;
                double mz = z0 + PILLAR / 2;
                for (int dir = 0; dir < 4; dir++) {
                    double ix = dir == 0 ? (cx == 0 ? x0 - 0.04 : x0 + PILLAR - 0.12) : dir == 1 ? mx - 0.15 : dir == 2 ? mx - 0.15 : mx - 0.15;
                    double iz = dir == 1 ? (cz == 0 ? z0 - 0.04 : z0 + PILLAR - 0.12) : mz - 0.15;
                    if (dir == 0) {
                        q.box(ix, 1.0, mz - 0.15, ix + 0.16, top - 0.4, mz + 0.15, Quads.RIBS, 1);
                    } else if (dir == 1) {
                        q.box(mx - 0.15, 1.0, iz, mx + 0.15, top - 0.4, iz + 0.16, Quads.RIBS, 1);
                    }
                }
                q.box(x0 - 0.05, top - 0.25, z0 - 0.05, x0 + PILLAR + 0.05, top, z0 + PILLAR + 0.05, Quads.CAP, 0);
                q.box(x0 - 0.05, 0.55, z0 - 0.05, x0 + PILLAR + 0.05, 1.0, z0 + PILLAR + 0.05, Quads.CAP, 0);
            }
        }

        // brass bands that run unbroken around the whole body
        int bands = h >= 12 ? 3 : h >= 6 ? 2 : 1;
        for (int i = 0; i < bands; i++) {
            double y = 0.8 + (top - 0.8) * (i + 1) / (bands + 1) - 0.25;
            band(q, w, d, y);
        }
        // vents low on the walls, trusses high up
        strip(q, w, d, 0.85, 1.55, Quads.VENT);
        if (h >= 7) {
            strip(q, w, d, top - 1.3, top - 0.45, Quads.TRUSS);
        }

        // roof and the one coil assembly on it
        q.box(0, top, 0, w, h, d, Quads.CAP, 2);
        roof(q, s, w, d, h, time);

        // the core inside, seen through the windows
        core(q, w, h, d, top, s.running(), time);

        // console on the controller's wall, bus ports and their pipework
        console(q, s);
        for (BlockPos bus : s.buses()) {
            port(q, s, bus);
        }
    }

    private static void wall(Quads q, Shape s, Direction face, double inset, double y0, double y1) {
        double w = s.w();
        double d = s.d();
        int i = face.ordinal() * 4;
        int[] win = s.windows();
        double wx0 = inset;
        double wx1 = w - inset;
        double wz0 = inset;
        double wz1 = d - inset;
        boolean has = win[i] >= 0;
        double a0 = has ? win[i] : 0;
        double b0 = has ? win[i + 1] : 0;
        double a1 = has ? win[i + 2] : 0;
        double b1 = has ? win[i + 3] : 0;
        boolean alongX = face == Direction.NORTH || face == Direction.SOUTH;
        double len = alongX ? w : d;
        int index = face.ordinal() >= 2 && face.ordinal() <= 3 ? face.ordinal() : face.ordinal();
        // the wall is split into the rectangles around the window; each is drawn with panels
        double[][] rects;
        if (has) {
            double lo = Math.max(a0, PILLAR);
            double hi = Math.min(a1, len - PILLAR);
            double bot = Math.max(b0, y0);
            double tp = Math.min(b1, y1);
            if (hi - lo < 0.5 || tp - bot < 0.5) {
                has = false;
                rects = new double[][] {{PILLAR, y0, len - PILLAR, y1}};
            } else {
                rects = new double[][] {{PILLAR, y0, lo, y1}, {hi, y0, len - PILLAR, y1}, {lo, y0, hi, bot}, {lo, tp, hi, y1}};
                window(q, face, wx0, wx1, wz0, wz1, lo, bot, hi, tp);
            }
        } else {
            rects = new double[][] {{PILLAR, y0, len - PILLAR, y1}};
        }
        for (double[] r : rects) {
            if (r[2] - r[0] <= 0.01 || r[3] - r[1] <= 0.01) {
                continue;
            }
            rect(q, face, wx0, wx1, wz0, wz1, r[0], r[1], r[2], r[3], Quads.PANEL, 2);
        }
    }

    /** A rectangle on the outer wall plane of a face, u along the wall and v up. */
    private static void rect(Quads q, Direction face, double wx0, double wx1, double wz0, double wz1, double u0, double v0, double u1, double v1,
            int tile, double cell) {
        switch (face) {
            case NORTH -> q.side(0, u0, v0, wz0, u1, v1, wz0 + 0.001, tile, cell);
            case SOUTH -> q.side(1, u0, v0, wz1 - 0.001, u1, v1, wz1, tile, cell);
            case WEST -> q.side(2, wx0, v0, u0, wx0 + 0.001, v1, u1, tile, cell);
            default -> q.side(3, wx1 - 0.001, v0, u0, wx1, v1, u1, tile, cell);
        }
    }

    private static void window(Quads q, Direction face, double wx0, double wx1, double wz0, double wz1, double u0, double v0, double u1, double v1) {
        double f = 0.12;
        // frame bars standing proud of the wall, then the pane
        int save = q.light;
        double depth = 0.12;
        switch (face) {
            case NORTH -> {
                frame(q, u0, v0, wz0 - depth, u1, v1, wz0 + 0.02, f, true);
            }
            case SOUTH -> {
                frame(q, u0, v0, wz1 - 0.02, u1, v1, wz1 + depth, f, true);
            }
            case WEST -> {
                frameZ(q, wx0 - depth, v0, u0, wx0 + 0.02, v1, u1, f);
            }
            default -> {
                frameZ(q, wx1 - 0.02, v0, u0, wx1 + depth, v1, u1, f);
            }
        }
        q.light = save;
    }

    private static void frame(Quads q, double x0, double y0, double z0, double x1, double y1, double z1, double f, boolean unused) {
        q.box(x0, y0, z0, x1, y0 + f, z1, Quads.TRIM, 0);
        q.box(x0, y1 - f, z0, x1, y1, z1, Quads.TRIM, 0);
        q.box(x0, y0 + f, z0, x0 + f, y1 - f, z1, Quads.TRIM, 0);
        q.box(x1 - f, y0 + f, z0, x1, y1 - f, z1, Quads.TRIM, 0);
        double zm = (z0 + z1) / 2;
        q.side(0, x0 + f, y0 + f, zm - 0.01, x1 - f, y1 - f, zm + 0.01, Quads.GLASS, 0);
        q.side(1, x0 + f, y0 + f, zm - 0.01, x1 - f, y1 - f, zm + 0.01, Quads.GLASS, 0);
    }

    private static void frameZ(Quads q, double x0, double y0, double z0, double x1, double y1, double z1, double f) {
        q.box(x0, y0, z0, x1, y0 + f, z1, Quads.TRIM, 0);
        q.box(x0, y1 - f, z0, x1, y1, z1, Quads.TRIM, 0);
        q.box(x0, y0 + f, z0, x1, y1 - f, z0 + f, Quads.TRIM, 0);
        q.box(x0, y0 + f, z1 - f, x1, y1 - f, z1, Quads.TRIM, 0);
        double xm = (x0 + x1) / 2;
        q.side(2, xm - 0.01, y0 + f, z0 + f, xm + 0.01, y1 - f, z1 - f, Quads.GLASS, 0);
        q.side(3, xm - 0.01, y0 + f, z0 + f, xm + 0.01, y1 - f, z1 - f, Quads.GLASS, 0);
    }

    private static void band(Quads q, double w, double d, double y) {
        double t = 0.5;
        double o = 0.06;
        q.box(PILLAR, y, WALL - o, w - PILLAR, y + t, WALL + 0.02, Quads.BAND, 1);
        q.box(PILLAR, y, d - WALL - 0.02, w - PILLAR, y + t, d - WALL + o, Quads.BAND, 1);
        q.box(WALL - o, y, PILLAR, WALL + 0.02, y + t, d - PILLAR, Quads.BAND, 1);
        q.box(w - WALL - 0.02, y, PILLAR, w - WALL + o, y + t, d - PILLAR, Quads.BAND, 1);
        // the band also wraps each pillar, so it reads as one ring
        for (int cx = 0; cx < 2; cx++) {
            for (int cz = 0; cz < 2; cz++) {
                double x0 = cx == 0 ? -0.04 : w - PILLAR - 0.04;
                double z0 = cz == 0 ? -0.04 : d - PILLAR - 0.04;
                q.box(x0, y - 0.03, z0, x0 + PILLAR + 0.08, y + t + 0.03, z0 + PILLAR + 0.08, Quads.BAND, 1);
            }
        }
    }

    private static void strip(Quads q, double w, double d, double y0, double y1, int tile) {
        double o = 0.03;
        q.box(PILLAR, y0, WALL - o, w - PILLAR, y1, WALL + 0.02, tile, 1);
        q.box(PILLAR, y0, d - WALL - 0.02, w - PILLAR, y1, d - WALL + o, tile, 1);
        q.box(WALL - o, y0, PILLAR, WALL + 0.02, y1, d - PILLAR, tile, 1);
        q.box(w - WALL - 0.02, y0, PILLAR, w - WALL + o, y1, d - PILLAR, tile, 1);
    }

    private static void roof(Quads q, Shape s, double w, double d, double h, float time) {
        double cx = w / 2;
        double cz = d / 2;
        double rx = Math.max(1.0, w * 0.32);
        double rz = Math.max(1.0, d * 0.32);
        double base = h;
        double tall = 0.55 + Math.min(1.2, Math.min(w, d) * 0.04);
        double wd = Math.max(0.55, Math.min(w, d) * 0.07);
        // four straight coil runs with a dark clamp at each corner of the ring
        q.box(cx - rx + wd, base, cz - rz - wd / 2, cx + rx - wd, base + tall, cz - rz + wd / 2, Quads.RIBS, 1);
        q.box(cx - rx + wd, base, cz + rz - wd / 2, cx + rx - wd, base + tall, cz + rz + wd / 2, Quads.RIBS, 1);
        q.box(cx - rx - wd / 2, base, cz - rz + wd, cx - rx + wd / 2, base + tall, cz + rz - wd, Quads.RIBS, 1);
        q.box(cx + rx - wd / 2, base, cz - rz + wd, cx + rx + wd / 2, base + tall, cz + rz - wd, Quads.RIBS, 1);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                q.box(cx + sx * rx - wd * 0.8, base, cz + sz * rz - wd * 0.8, cx + sx * rx + wd * 0.8, base + tall + 0.1, cz + sz * rz + wd * 0.8,
                        Quads.PILLAR, 0);
            }
        }
        // center vent plate and the cyan pads at the corners of the roof
        q.box(cx - rx * 0.35, base, cz - rz * 0.35, cx + rx * 0.35, base + 0.12, cz + rz * 0.35, Quads.VENT, 1);
        int save = q.light;
        q.light = Quads.FULL_BRIGHT;
        int pad = s.overheated() ? Quads.VIOLET : Quads.CYAN;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                double px = cx + sx * (rx + 1.1);
                double pz = cz + sz * (rz + 1.1);
                if (px > 1.0 && px < w - 1.0 && pz > 1.0 && pz < d - 1.0) {
                    q.box(px - 0.3, base, pz - 0.3, px + 0.3, base + 0.08, pz + 0.3, pad, 0);
                }
            }
        }
        q.light = save;
    }

    private static void core(Quads q, double w, double h, double d, double top, boolean running, float time) {
        int save = q.light;
        int color = q.color;
        double cx = w / 2;
        double cz = d / 2;
        double r = Math.max(0.35, Math.min(w, d) * 0.1);
        double fr = r + Math.max(0.5, Math.min(w, d) * 0.12);
        q.light = Quads.FULL_BRIGHT;
        q.color = running ? 0xFFFFFFFF : 0xFF4A5A66;
        double pulse = running ? 0.85 + 0.15 * Math.sin(time * 0.3) : 0.6;
        q.box(cx - r, 0.9, cz - r, cx + r, top - 0.1, cz + r, Quads.CYAN, 1);
        q.color = running ? 0xFFFFFFFF : 0xFF3C3550;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                q.box(cx + sx * fr - 0.1, 0.9, cz + sz * fr - 0.1, cx + sx * fr + 0.1, top - 0.1, cz + sz * fr + 0.1, Quads.VIOLET, 0);
            }
        }
        for (double y = 1.6; y < top - 0.5; y += 2.4) {
            q.box(cx - fr - 0.1, y, cz - fr - 0.1, cx + fr + 0.1, y + 0.18, cz + fr + 0.1, Quads.VIOLET, 0);
        }
        q.light = save;
        q.color = color;
        // the plates the core stands on
        q.box(cx - fr - 0.3, 0.8, cz - fr - 0.3, cx + fr + 0.3, 1.0, cz + fr + 0.3, Quads.TRIM, 0);
        if (pulse < 0) {
            q.color = color;
        }
    }

    private static void console(Quads q, Shape s) {
        BlockPos c = s.controller();
        double w = s.w();
        double d = s.d();
        double h = s.h();
        double x = c.getX();
        double y = c.getY();
        double z = c.getZ();
        if (c.getY() == 0 || c.getY() == h - 1) {
            return;
        }
        double o = 0.28;
        if (c.getZ() == 0) {
            q.box(x + 0.1, y + 0.1, WALL - o, x + 0.9, y + 0.9, WALL + 0.02, Quads.CONSOLE, 0);
        } else if (c.getZ() == d - 1) {
            q.box(x + 0.1, y + 0.1, d - WALL - 0.02, x + 0.9, y + 0.9, d - WALL + o, Quads.CONSOLE, 0);
        } else if (c.getX() == 0) {
            q.box(WALL - o, y + 0.1, z + 0.1, WALL + 0.02, y + 0.9, z + 0.9, Quads.CONSOLE, 0);
        } else if (c.getX() == w - 1) {
            q.box(w - WALL - 0.02, y + 0.1, z + 0.1, w - WALL + o, y + 0.9, z + 0.9, Quads.CONSOLE, 0);
        }
    }

    /** A bus port on the wall it sits in, with a copper pipe running down to the plinth. */
    private static void port(Quads q, Shape s, BlockPos b) {
        double w = s.w();
        double d = s.d();
        double h = s.h();
        double x = b.getX();
        double y = b.getY();
        double z = b.getZ();
        if (b.getY() == 0 || b.getY() == h - 1) {
            return;
        }
        int save = q.light;
        double o = 0.3;
        double px0 = x + 0.25;
        double px1 = x + 0.75;
        double pz0 = z + 0.25;
        double pz1 = z + 0.75;
        if (b.getZ() == 0 || b.getZ() == d - 1 || b.getX() == 0 || b.getX() == w - 1) {
            boolean north = b.getZ() == 0;
            boolean south = b.getZ() == d - 1;
            boolean west = b.getX() == 0;
            double zf = north ? WALL - o : south ? d - WALL : 0;
            double zt = north ? WALL : south ? d - WALL + o : 0;
            double xf = west ? WALL - o : w - WALL;
            double xt = west ? WALL : w - WALL + o;
            if (north || south) {
                q.box(px0, y + 0.25, zf, px1, y + 0.75, zt, Quads.PIPE, 0);
                q.light = Quads.FULL_BRIGHT;
                q.box(px0 + 0.1, y + 0.35, north ? zf - 0.02 : zt - 0.02 + 0.04, px1 - 0.1, y + 0.65, north ? zf + 0.02 : zt + 0.02 + 0.04, Quads.CYAN, 0);
                q.light = save;
                q.box(x + 0.4, 0.55, zf, x + 0.6, y + 0.25, zt, Quads.PIPE, 0);
            } else {
                q.box(xf, y + 0.25, pz0, xt, y + 0.75, pz1, Quads.PIPE, 0);
                q.light = Quads.FULL_BRIGHT;
                q.box(west ? xf - 0.02 : xt - 0.02 + 0.04, y + 0.35, pz0 + 0.1, west ? xf + 0.02 : xt + 0.02 + 0.04, y + 0.65, pz1 - 0.1, Quads.CYAN, 0);
                q.light = save;
                q.box(xf, 0.55, z + 0.4, xt, y + 0.25, z + 0.6, Quads.PIPE, 0);
            }
        }
    }
}
