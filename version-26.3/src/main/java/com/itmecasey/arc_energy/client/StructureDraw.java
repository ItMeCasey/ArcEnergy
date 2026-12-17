package com.itmecasey.arc_energy.client;

/**
 * Draws a formed reactor or capacitor as one machine. The outside is a few whole parts sized to the box, not a block per cell: a
 * plinth, four walls with the windows cut out of them, four corner pillars with a narrow channel and a copper line in it, brass
 * bands that run all the way round, a vent strip and a truss strip, a roof slab and one coil ring. Their materials are seamless, so
 * no block edge shows. Only what depends on which block is where is drawn per cell: the glowing core inside, the ports and the console.
 */
final class StructureDraw {
    static final int AIR = 0, CASING = 1, GLASS = 2, COIL = 3, FRAME = 4, BUS = 5, CONTROLLER = 6;

    /** The box and what is where. {@code cam} is the camera in the box's own coordinates, to decide how much of the inside to draw. */
    record Shape(int w, int h, int d, byte[] kinds, int[] windows, boolean capacitor, boolean running, boolean overheated, double camX, double camY,
            double camZ) {
        int kind(int x, int y, int z) {
            if (x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d) {
                return -1;
            }
            int i = (y * d + z) * w + x;
            return i < kinds.length ? kinds[i] : AIR;
        }

        boolean shell(int k) {
            return k == CASING || k == GLASS || k == BUS || k == CONTROLLER;
        }
    }

    private static final double INSIDE_RADIUS = 20;
    // face index -> step: 0 north (-z), 1 south (+z), 2 west (-x), 3 east (+x), 4 up, 5 down
    private static final int[][] STEP = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
    /** The scan numbers faces by Direction (down, up, north, south, west, east); this file numbers them north, south, west, east. */
    private static final int[] DIRECTION = {2, 3, 4, 5};
    private static final double OUT = 0.14;

    private StructureDraw() {
    }

    static void draw(Quads q, Shape s, float time) {
        outside(q, s);
        if (!q.glassPass) {
            roof(q, s);
            floorAndCeiling(q, s);
            inside(q, s, time);
            if (s.running()) {
                bolts(q, s, time);
            }
            pipes(q, s);
        }
    }

    private static int[] bandRows(Shape s) {
        int rows = s.h() >= 12 ? 3 : s.h() >= 6 ? 2 : 1;
        int[] out = new int[rows];
        for (int i = 1; i <= rows; i++) {
            out[i - 1] = (int) Math.round(1 + (s.h() - 2.0) * i / (rows + 1));
        }
        return out;
    }

    /** The window of a wall as u0, v0, u1, v1 in blocks along the wall and up, or null. */
    private static int[] window(Shape s, int f) {
        int i = DIRECTION[f] * 4;
        int[] w = s.windows();
        return w[i] < 0 ? null : new int[] {w[i], w[i + 1], w[i + 2], w[i + 3]};
    }

    private static double length(Shape s, int f) {
        return f < 2 ? s.w() : s.d();
    }

    /** A flat piece of a wall: u runs along the wall, v up; {@code lift} moves it out of the wall plane (negative goes in). */
    private static void plate(Quads q, Shape s, int f, double u0, double v0, double u1, double v1, int tile, double lift) {
        if (u1 - u0 < 1e-6 || v1 - v0 < 1e-6) {
            return;
        }
        double w = s.w();
        double d = s.d();
        switch (f) {
            case 0 -> q.side(0, u0, v0, -lift, u1, v1, 1 - lift, tile);
            case 1 -> q.side(1, u0, v0, d - 1 + lift, u1, v1, d + lift, tile);
            case 2 -> q.side(2, -lift, v0, u0, 1 - lift, v1, u1, tile);
            default -> q.side(3, w - 1 + lift, v0, u0, w + lift, v1, u1, tile);
        }
    }

    /** A solid strip standing proud of a wall. */
    private static void strip(Quads q, Shape s, int f, double u0, double v0, double u1, double v1, double depth, int tile) {
        double w = s.w();
        double d = s.d();
        switch (f) {
            case 0 -> q.box(u0, v0, -depth, u1, v1, 0, tile);
            case 1 -> q.box(u0, v0, d, u1, v1, d + depth, tile);
            case 2 -> q.box(-depth, v0, u0, 0, v1, u1, tile);
            default -> q.box(w, v0, u0, w + depth, v1, u1, tile);
        }
    }

    private static void outside(Quads q, Shape s) {
        double w = s.w();
        double h = s.h();
        double d = s.d();
        if (!q.glassPass) {
            q.box(-0.12, 0, -0.12, w + 0.12, 1, d + 0.12, Quads.FOOT);
            q.box(-0.12, h - 1, -0.12, w + 0.12, h, d + 0.12, Quads.CAP);
        }
        for (int f = 0; f < 4; f++) {
            wall(q, s, f);
        }
        if (q.glassPass) {
            return;
        }
        for (int cx = 0; cx < 2; cx++) {
            for (int cz = 0; cz < 2; cz++) {
                pillar(q, s, cx, cz);
            }
        }
        for (int y = 1; y < s.h() - 1; y++) {
            for (int z = 0; z < s.d(); z++) {
                for (int x = 0; x < s.w(); x++) {
                    int k = s.kind(x, y, z);
                    if (k != BUS && k != CONTROLLER) {
                        continue;
                    }
                    for (int f = 0; f < 4; f++) {
                        if (s.kind(x + STEP[f][0], y, z + STEP[f][2]) == -1) {
                            fitting(q, s, k, f, x, y, z);
                        }
                    }
                }
            }
        }
    }

    private static void wall(Quads q, Shape s, int f) {
        double len = length(s, f);
        double h = s.h();
        int[] win = window(s, f);
        double u0 = 1;
        double u1 = len - 1;
        if (win != null) {
            double wu0 = Math.max(u0, win[0]);
            double wu1 = Math.min(u1, win[2]);
            double wv0 = Math.max(1, win[1]);
            double wv1 = Math.min(h - 1, win[3]);
            if (wu1 - wu0 >= 1 && wv1 - wv0 >= 1) {
                if (!q.glassPass) {
                    plate(q, s, f, u0, 1, wu0, h - 1, Quads.PLATE, 0);
                    plate(q, s, f, wu1, 1, u1, h - 1, Quads.PLATE, 0);
                    plate(q, s, f, wu0, 1, wu1, wv0, Quads.PLATE, 0);
                    plate(q, s, f, wu0, wv1, wu1, h - 1, Quads.PLATE, 0);
                    windowFrame(q, s, f, wu0, wv0, wu1, wv1);
                }
                // one pane for the whole opening, a little back from the wall
                plate(q, s, f, wu0, wv0, wu1, wv1, Quads.GLASS, -0.2);
                decorate(q, s, f, u0, u1, wu0, wu1, wv0, wv1);
                return;
            }
        }
        if (!q.glassPass) {
            plate(q, s, f, u0, 1, u1, h - 1, Quads.PLATE, 0);
            decorate(q, s, f, u0, u1, 0, 0, 0, 0);
        }
    }

    /** The bands, the vent strip and the truss strip, each one piece across the whole wall, broken only by a window. */
    private static void decorate(Quads q, Shape s, int f, double u0, double u1, double wu0, double wu1, double wv0, double wv1) {
        double h = s.h();
        boolean hasWindow = wu1 > wu0;
        for (int y : bandRows(s)) {
            double v0 = y - 0.22;
            double v1 = y + 0.22;
            strip(q, s, f, u0, v0, u1, v1, 0.07, Quads.BAND);
        }
        if (h >= 5) {
            if (!hasWindow || wv0 >= 2.2) {
                strip(q, s, f, u0, 1.15, u1, 1.95, 0.04, Quads.VENT);
            }
            if (!hasWindow || wv1 <= h - 2.2) {
                strip(q, s, f, u0, h - 1.95, u1, h - 1.15, 0.04, Quads.TRUSS);
            }
        }
    }

    private static void windowFrame(Quads q, Shape s, int f, double u0, double v0, double u1, double v1) {
        double t = 0.18;
        double depth = 0.1;
        strip(q, s, f, u0 - 0.04, v1 - t, u1 + 0.04, v1 + 0.04, depth, Quads.TRIM);
        strip(q, s, f, u0 - 0.04, v0 - 0.04, u1 + 0.04, v0 + t, depth, Quads.TRIM);
        strip(q, s, f, u0 - 0.04, v0 - 0.04, u0 + t, v1 + 0.04, depth, Quads.TRIM);
        strip(q, s, f, u1 - t, v0 - 0.04, u1 + 0.04, v1 + 0.04, depth, Quads.TRIM);
    }

    /** A full-height pillar that stands proud, with a narrow channel cut into each outer face and a thin copper line running in it. */
    private static void pillar(Quads q, Shape s, int cx, int cz) {
        double w = s.w();
        double d = s.d();
        double h = s.h();
        double x0 = cx == 0 ? -OUT : w - 1;
        double x1 = cx == 0 ? 1 : w + OUT;
        double z0 = cz == 0 ? -OUT : d - 1;
        double z1 = cz == 0 ? 1 : d + OUT;
        q.box(x0, 1, z0, x1, h - 1, z1, Quads.PILLAR);
        // the corner's feet and caps
        q.box(x0 - 0.1, 0, z0 - 0.1, x1 + 0.1, 1, z1 + 0.1, Quads.FOOT);
        q.box(x0 - 0.1, h - 1, z0 - 0.1, x1 + 0.1, h, z1 + 0.1, Quads.CAP);
        // channels: a dark slot in each outer face, a copper line in the slot
        double slotX = cx == 0 ? x0 - 0.004 : x1 + 0.004;
        double slotZ = cz == 0 ? z0 - 0.004 : z1 + 0.004;
        double mz = (z0 + z1) / 2;
        double mx = (x0 + x1) / 2;
        double lo = 1.5;
        double hi = h - 1.5;
        if (hi > lo) {
            q.box(slotX - (cx == 0 ? 0.01 : 0), lo, mz - 0.2, slotX + (cx == 0 ? 0 : 0.01), hi, mz + 0.2, Quads.DARK);
            q.box(slotX - (cx == 0 ? 0.04 : 0), lo + 0.1, mz - 0.06, slotX + (cx == 0 ? 0 : 0.04), hi - 0.1, mz + 0.06, Quads.COIL);
            q.box(mx - 0.2, lo, slotZ - (cz == 0 ? 0.01 : 0), mx + 0.2, hi, slotZ + (cz == 0 ? 0 : 0.01), Quads.DARK);
            q.box(mx - 0.06, lo + 0.1, slotZ - (cz == 0 ? 0.04 : 0), mx + 0.06, hi - 0.1, slotZ + (cz == 0 ? 0 : 0.04), Quads.COIL);
        }
        // the bands wrap the pillar too
        for (int y : bandRows(s)) {
            q.box(x0 - 0.07, y - 0.22, z0 - 0.07, x1 + 0.07, y + 0.22, z1 + 0.07, Quads.BAND);
        }
    }

    /** What the bus and the controller put on their wall: the port, and the console in its frame. */
    private static void fitting(Quads q, Shape s, int k, int f, int x, int y, int z) {
        int save = q.light;
        int tile = k == BUS ? (s.capacitor() ? Quads.PORT2 : Quads.PORT) : (s.capacitor() ? Quads.CONSOLE2 : Quads.CONSOLE);
        double o = 0.12;
        switch (f) {
            case 0 -> q.box(x + 0.1, y + 0.1, -o, x + 0.9, y + 0.9, 0, tile);
            case 1 -> q.box(x + 0.1, y + 0.1, s.d(), x + 0.9, y + 0.9, s.d() + o, tile);
            case 2 -> q.box(-o, y + 0.1, z + 0.1, 0, y + 0.9, z + 0.9, tile);
            default -> q.box(s.w(), y + 0.1, z + 0.1, s.w() + o, y + 0.9, z + 0.9, tile);
        }
        q.light = save;
    }

    private static void roof(Quads q, Shape s) {
        double w = s.w();
        double d = s.d();
        double h = s.h();
        double cx = w / 2;
        double cz = d / 2;
        double rx = Math.max(1.0, w * 0.3);
        double rz = Math.max(1.0, d * 0.3);
        double tall = 0.6;
        double wd = 0.6;
        // one ring: the runs along x are wound along x, the runs along z along z, so the copper reads as one coil
        q.box(cx - rx + wd, h, cz - rz - wd / 2, cx + rx - wd, h + tall, cz - rz + wd / 2, Quads.COIL_H);
        q.box(cx - rx + wd, h, cz + rz - wd / 2, cx + rx - wd, h + tall, cz + rz + wd / 2, Quads.COIL_H);
        q.box(cx - rx - wd / 2, h, cz - rz + wd, cx - rx + wd / 2, h + tall, cz + rz - wd, Quads.COIL);
        q.box(cx + rx - wd / 2, h, cz - rz + wd, cx + rx + wd / 2, h + tall, cz + rz - wd, Quads.COIL);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                q.box(cx + sx * rx - wd * 0.8, h, cz + sz * rz - wd * 0.8, cx + sx * rx + wd * 0.8, h + tall + 0.1, cz + sz * rz + wd * 0.8, Quads.PILLAR);
            }
        }
        for (int sx = 0; sx < 2; sx++) {
            for (int sz = 0; sz < 2; sz++) {
                double px = sx == 0 ? -OUT - 0.1 : w - 1;
                double pz = sz == 0 ? -OUT - 0.1 : d - 1;
                q.box(px, h, pz, px + 1 + OUT + 0.1, h + 0.3, pz + 1 + OUT + 0.1, Quads.CAP);
            }
        }
        int save = q.light;
        q.light = Quads.FULL_BRIGHT;
        int pad = s.overheated() ? Quads.VIOLET : s.capacitor() ? Quads.VIOLET : Quads.CYAN;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                double px = cx + sx * (rx + 1.2);
                double pz = cz + sz * (rz + 1.2);
                if (px > 1.5 && px < w - 1.5 && pz > 1.5 && pz < d - 1.5) {
                    q.box(px - 0.3, h, pz - 0.3, px + 0.3, h + 0.07, pz + 0.3, pad);
                }
            }
        }
        q.light = save;
    }

    private static void floorAndCeiling(Quads q, Shape s) {
        if (s.w() > 2 && s.d() > 2) {
            q.side(4, 1, 1, 1, s.w() - 1, 1, s.d() - 1, Quads.DARK);
            q.side(5, 1, s.h() - 1, 1, s.w() - 1, s.h() - 1, s.d() - 1, Quads.DARK);
        }
    }

    /** Lightning between the core and the walls: short bolts that step along the axes and change every few ticks. */
    private static void bolts(Quads q, Shape s, float time) {
        int save = q.light;
        int color = q.color;
        q.light = Quads.FULL_BRIGHT;
        q.color = 0xFFFFFFFF;
        int tile = s.capacitor() ? Quads.VIOLET : Quads.CYAN;
        double cx = s.w() / 2.0;
        double cz = s.d() / 2.0;
        long beat = (long) (time / 3);
        for (int i = 0; i < 6; i++) {
            java.util.Random r = new java.util.Random(beat * 7919L + i * 104729L);
            double x = cx + (r.nextDouble() - 0.5) * 0.5;
            double y = 1.4 + r.nextDouble() * Math.max(0.5, s.h() - 3.2);
            double z = cz + (r.nextDouble() - 0.5) * 0.5;
            double tx = r.nextBoolean() ? 1.6 : s.w() - 1.6;
            double tz = r.nextBoolean() ? 1.6 : s.d() - 1.6;
            for (int step = 0; step < 7; step++) {
                double nx = x + (tx - x) * 0.3 + (r.nextDouble() - 0.5) * 0.8;
                double nz = z + (tz - z) * 0.3 + (r.nextDouble() - 0.5) * 0.8;
                double ny = y + (r.nextDouble() - 0.5) * 1.0;
                q.box(Math.min(x, nx) - 0.03, y - 0.03, z - 0.03, Math.max(x, nx) + 0.03, y + 0.03, z + 0.03, tile);
                q.box(nx - 0.03, Math.min(y, ny) - 0.03, z - 0.03, nx + 0.03, Math.max(y, ny) + 0.03, z + 0.03, tile);
                q.box(nx - 0.03, ny - 0.03, Math.min(z, nz) - 0.03, nx + 0.03, ny + 0.03, Math.max(z, nz) + 0.03, tile);
                x = nx;
                y = ny;
                z = nz;
            }
        }
        q.light = save;
        q.color = color;
    }

    /** Copper pipe along the foot of each wall that has a bus or the console, and up from the plinth to each bus. */
    private static void pipes(Quads q, Shape s) {
        boolean[] wall = new boolean[4];
        for (int y = 1; y < s.h() - 1; y++) {
            for (int z = 0; z < s.d(); z++) {
                for (int x = 0; x < s.w(); x++) {
                    int k = s.kind(x, y, z);
                    if (k != BUS && k != CONTROLLER) {
                        continue;
                    }
                    for (int f = 0; f < 4; f++) {
                        if (s.kind(x + STEP[f][0], y, z + STEP[f][2]) != -1) {
                            continue;
                        }
                        wall[f] = true;
                        if (k == BUS) {
                            double pd = 0.14;
                            switch (f) {
                                case 0 -> q.box(x + 0.35, 1.2, z - pd, x + 0.65, y + 0.5, z - pd + 0.2, Quads.COIL);
                                case 1 -> q.box(x + 0.35, 1.2, z + 1 + pd - 0.2, x + 0.65, y + 0.5, z + 1 + pd, Quads.COIL);
                                case 2 -> q.box(x - pd, 1.2, z + 0.35, x - pd + 0.2, y + 0.5, z + 0.65, Quads.COIL);
                                default -> q.box(x + 1 + pd - 0.2, 1.2, z + 0.35, x + 1 + pd, y + 0.5, z + 0.65, Quads.COIL);
                            }
                        } else {
                            // the console stands out of its wall in a frame
                            double o = 0.12;
                            switch (f) {
                                case 0 -> q.box(x + 0.05, y + 0.05, z - o, x + 0.95, y + 0.1, z, Quads.TRIM);
                                case 1 -> q.box(x + 0.05, y + 0.05, z + 1, x + 0.95, y + 0.1, z + 1 + o, Quads.TRIM);
                                case 2 -> q.box(x - o, y + 0.05, z + 0.05, x, y + 0.1, z + 0.95, Quads.TRIM);
                                default -> q.box(x + 1, y + 0.05, z + 0.05, x + 1 + o, y + 0.1, z + 0.95, Quads.TRIM);
                            }
                        }
                    }
                }
            }
        }
        double w = s.w();
        double d = s.d();
        if (wall[0]) q.box(0.9, 0.5, -0.12, w - 0.9, 0.85, 0.05, Quads.COIL);
        if (wall[1]) q.box(0.9, 0.5, d - 0.05, w - 0.9, 0.85, d + 0.12, Quads.COIL);
        if (wall[2]) q.box(-0.12, 0.5, 0.9, 0.05, 0.85, d - 0.9, Quads.COIL);
        if (wall[3]) q.box(w - 0.05, 0.5, 0.9, w + 0.12, 0.85, d - 0.9, Quads.COIL);
    }

    private static boolean linked(int k) {
        return k == COIL || k == FRAME;
    }

    private static void inside(Quads q, Shape s, float time) {
        int xa = (int) Math.max(1, Math.floor(s.camX() - INSIDE_RADIUS));
        int xb = (int) Math.min(s.w() - 2, Math.ceil(s.camX() + INSIDE_RADIUS));
        int ya = (int) Math.max(1, Math.floor(s.camY() - INSIDE_RADIUS));
        int yb = (int) Math.min(s.h() - 2, Math.ceil(s.camY() + INSIDE_RADIUS));
        int za = (int) Math.max(1, Math.floor(s.camZ() - INSIDE_RADIUS));
        int zb = (int) Math.min(s.d() - 2, Math.ceil(s.camZ() + INSIDE_RADIUS));
        int light = q.light;
        int color = q.color;
        int core = s.capacitor() ? Quads.VIOLET : Quads.CYAN;
        int strut = s.capacitor() ? Quads.AMBER : Quads.VIOLET;
        int lit = s.running() ? 0xFFFFFFFF : 0xFF4A5A66;
        for (int y = ya; y <= yb; y++) {
            for (int z = za; z <= zb; z++) {
                for (int x = xa; x <= xb; x++) {
                    int k = s.kind(x, y, z);
                    if (!linked(k)) {
                        continue;
                    }
                    double dx = x + 0.5 - s.camX();
                    double dy = y + 0.5 - s.camY();
                    double dz = z + 0.5 - s.camZ();
                    if (dx * dx + dy * dy + dz * dz > INSIDE_RADIUS * INSIDE_RADIUS) {
                        continue;
                    }
                    if (k == COIL) {
                        coil(q, s, x, y, z, core, lit);
                    } else {
                        node(q, s, x, y, z, strut, lit);
                    }
                }
            }
        }
        q.light = light;
        q.color = color;
    }

    private static void coil(Quads q, Shape s, int x, int y, int z, int core, int lit) {
        boolean below = s.kind(x, y - 1, z) == COIL;
        boolean above = s.kind(x, y + 1, z) == COIL;
        double y0 = below ? y : y + 0.1;
        double y1 = above ? y + 1 : y + 0.9;
        q.box(x + 0.2, y0, z + 0.2, x + 0.8, y1, z + 0.8, Quads.COIL);
        if (!below) {
            q.box(x + 0.14, y, z + 0.14, x + 0.86, y + 0.1, z + 0.86, Quads.TRIM);
        }
        if (!above) {
            q.box(x + 0.14, y + 0.9, z + 0.14, x + 0.86, y + 1, z + 0.86, Quads.TRIM);
        }
        int save = q.light;
        q.light = Quads.FULL_BRIGHT;
        q.color = lit;
        q.box(x + 0.4, y, z + 0.4, x + 0.6, y + 1, z + 0.6, core);
        q.light = save;
        q.color = 0xFFFFFFFF;
        arms(q, s, x, y, z, 0.8, Quads.TRIM);
    }

    private static void node(Quads q, Shape s, int x, int y, int z, int strut, int lit) {
        int save = q.light;
        q.light = Quads.FULL_BRIGHT;
        q.color = lit;
        q.box(x + 0.36, y + 0.36, z + 0.36, x + 0.64, y + 0.64, z + 0.64, strut);
        q.box(x + 0.42, y + 0.64, z + 0.42, x + 0.58, linked(s.kind(x, y + 1, z)) ? y + 1 : y + 0.64, z + 0.58, strut);
        q.box(x + 0.42, linked(s.kind(x, y - 1, z)) ? y : y + 0.36, z + 0.42, x + 0.58, y + 0.36, z + 0.58, strut);
        arms(q, s, x, y, z, 0.64, strut);
        q.light = save;
        q.color = 0xFFFFFFFF;
    }

    /** Struts from a cell's middle to each side neighbor that is a coil or a frame, so the lattice runs on from block to block. */
    private static void arms(Quads q, Shape s, int x, int y, int z, double from, int tile) {
        double lo = 1 - from;
        if (linked(s.kind(x + 1, y, z))) {
            q.box(x + from, y + 0.42, z + 0.42, x + 1, y + 0.58, z + 0.58, tile);
        }
        if (linked(s.kind(x - 1, y, z))) {
            q.box(x, y + 0.42, z + 0.42, x + lo, y + 0.58, z + 0.58, tile);
        }
        if (linked(s.kind(x, y, z + 1))) {
            q.box(x + 0.42, y + 0.42, z + from, x + 0.58, y + 0.58, z + 1, tile);
        }
        if (linked(s.kind(x, y, z - 1))) {
            q.box(x + 0.42, y + 0.42, z, x + 0.58, y + 0.58, z + lo, tile);
        }
    }
}
