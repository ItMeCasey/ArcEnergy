package com.itmecasey.arc_energy.client;

/**
 * Draws a formed reactor or capacitor as one connected design. Every place of the box shows the piece that stands for the block
 * there: casing is wall (pillar, plinth, brass band, vents and plates that meet edge to edge), glass is a clear window with a frame
 * around the whole opening, a coil is a sleeve of copper around a glowing core, a frame is a node with struts that join its neighbors,
 * a bus is a port and the controller is the console. Nothing is stretched: one tile is one block.
 */
final class StructureDraw {
    static final int AIR = 0, CASING = 1, GLASS = 2, COIL = 3, FRAME = 4, BUS = 5, CONTROLLER = 6;

    /** The box and what is where. {@code cam} is the camera in the box's own coordinates, to decide how much of the inside to draw. */
    record Shape(int w, int h, int d, byte[] kinds, boolean capacitor, boolean running, boolean overheated, double camX, double camY, double camZ) {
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

    private static boolean bandRow(Shape s, int y) {
        int rows = s.h() >= 12 ? 3 : s.h() >= 6 ? 2 : 1;
        for (int i = 1; i <= rows; i++) {
            if (y == Math.round((s.h() - 1) * (double) i / (rows + 1))) {
                return true;
            }
        }
        return false;
    }

    private static void outside(Quads q, Shape s) {
        for (int y = 0; y < s.h(); y++) {
            for (int z = 0; z < s.d(); z++) {
                for (int x = 0; x < s.w(); x++) {
                    int k = s.kind(x, y, z);
                    if (!s.shell(k)) {
                        continue;
                    }
                    boolean corner = (x == 0 || x == s.w() - 1) && (z == 0 || z == s.d() - 1);
                    if (corner) {
                        pillar(q, s, x, y, z);
                    }
                    for (int f = 0; f < 6; f++) {
                        if (s.kind(x + STEP[f][0], y + STEP[f][1], z + STEP[f][2]) != -1 || corner && f < 4) {
                            continue;
                        }
                        face(q, s, k, f, x, y, z);
                    }
                }
            }
        }
    }

    private static void face(Quads q, Shape s, int k, int f, int x, int y, int z) {
        boolean side = f < 4;
        boolean corner = (x == 0 || x == s.w() - 1) && (z == 0 || z == s.d() - 1);
        if (k == GLASS) {
            // the pane sits a little back from the wall, inside its frame
            double in = 0.2;
            q.side(f, x - STEP[f][0] * in, y - STEP[f][1] * in, z - STEP[f][2] * in, x + 1 - STEP[f][0] * in, y + 1 - STEP[f][1] * in,
                    z + 1 - STEP[f][2] * in, Quads.GLASS);
            frame(q, s, f, x, y, z);
            return;
        }
        int tile;
        if (k == BUS) {
            tile = s.capacitor() ? Quads.PORT2 : Quads.PORT;
        } else if (k == CONTROLLER && side) {
            tile = s.capacitor() ? Quads.CONSOLE2 : Quads.CONSOLE;
        } else if (!side) {
            tile = f == 4 ? Quads.CAP : Quads.FOOT;
        } else if (y == 0) {
            tile = Quads.FOOT;
        } else if (y == 1 && (x + z) % 2 == 0) {
            tile = Quads.VENT;
        } else if (s.h() >= 5 && y == s.h() - 2) {
            tile = Quads.TRUSS;
        } else {
            tile = Quads.PLATE;
        }
        q.side(f, x, y, z, x + 1, y + 1, z + 1, tile);
        if (side && k != GLASS && bandRow(s, y) && y > 0 && y < s.h() - 1) {
            relief(q, f, x, y + 0.28, z, 0.44, 0.07, Quads.BAND);
        }
        if (k == CONTROLLER && side || k == BUS && side) {
            int save = q.light;
            q.light = Quads.FULL_BRIGHT;
            relief(q, f, x + 0.0, y + 0.42, z, 0.16, 0.03, s.capacitor() ? Quads.AMBER : Quads.CYAN);
            q.light = save;
        }
    }

    /** A corner pillar: stands proud of the walls, with a foot, a cap, a copper inlay up each outer face and the brass band wrapped round it. */
    private static void pillar(Quads q, Shape s, int x, int y, int z) {
        double out = 0.14;
        double ex0 = x == 0 ? -out : 0;
        double ex1 = x == s.w() - 1 ? out : 0;
        double ez0 = z == 0 ? -out : 0;
        double ez1 = z == s.d() - 1 ? out : 0;
        boolean foot = y == 0;
        boolean cap = y == s.h() - 1;
        double grow = foot || cap ? 0.12 : 0;
        int tile = foot ? Quads.FOOT : cap ? Quads.CAP : Quads.PILLAR;
        q.box(x + ex0 - grow * (x == 0 ? 1 : 0), y, z + ez0 - grow * (z == 0 ? 1 : 0), x + 1 + ex1 + grow * (x != 0 ? 1 : 0), y + 1,
                z + 1 + ez1 + grow * (z != 0 ? 1 : 0), tile);
        if (!foot && !cap) {
            double sx = x == 0 ? x + ex0 - 0.05 : x + 1 + ex1;
            double sz = z == 0 ? z + ez0 - 0.05 : z + 1 + ez1;
            // the inlay on the face that looks along x and on the one that looks along z
            q.box(sx, y, z + 0.35, sx + 0.05, y + 1, z + 0.65, Quads.COIL);
            q.box(x + 0.35, y, sz, x + 0.65, y + 1, sz + 0.05, Quads.COIL);
            if (bandRow(s, y)) {
                q.box(x + ex0 - 0.07, y + 0.28, z + ez0 - 0.07, x + 1 + ex1 + 0.07, y + 0.72, z + 1 + ez1 + 0.07, Quads.BAND);
            }
        }
    }

    /** A strip standing {@code depth} proud of a face, across the whole cell, from {@code y0} up {@code height}. */
    private static void relief(Quads q, int f, double x, double y0, double z, double height, double depth, int tile) {
        double y1 = y0 + height;
        switch (f) {
            case 0 -> q.box(x, y0, z - depth, x + 1, y1, z, tile);
            case 1 -> q.box(x, y0, z + 1, x + 1, y1, z + 1 + depth, tile);
            case 2 -> q.box(x - depth, y0, z, x, y1, z + 1, tile);
            case 3 -> q.box(x + 1, y0, z, x + 1 + depth, y1, z + 1, tile);
            default -> {
            }
        }
    }

    /** The frame around a window: a bar on each edge of a glass cell that has no glass next to it, so the whole opening is outlined once. */
    private static void frame(Quads q, Shape s, int f, int x, int y, int z) {
        if (f > 3) {
            return;
        }
        double t = 0.14;
        double depth = 0.1;
        int[] along = f < 2 ? new int[] {1, 0, 0} : new int[] {0, 0, 1};
        // up and down
        if (s.kind(x, y + 1, z) != GLASS) {
            bar(q, f, x, y + 1 - t, z, 1, t, depth);
        }
        if (s.kind(x, y - 1, z) != GLASS) {
            bar(q, f, x, y, z, 1, t, depth);
        }
        // the two sides along the wall
        int bx = x - along[0];
        int bz = z - along[2];
        int ax = x + along[0];
        int az = z + along[2];
        if (s.kind(bx, y, bz) != GLASS) {
            post(q, f, x, y, z, 0, t, depth);
        }
        if (s.kind(ax, y, az) != GLASS) {
            post(q, f, x, y, z, 1, t, depth);
        }
    }

    private static void bar(Quads q, int f, double x, double y, double z, double length, double height, double depth) {
        relief(q, f, x, y, z, height, depth, Quads.TRIM);
    }

    private static void post(Quads q, int f, int x, int y, int z, int end, double t, double depth) {
        double a = end == 0 ? 0 : 1 - t;
        switch (f) {
            case 0 -> q.box(x + a, y, z - depth, x + a + t, y + 1, z, Quads.TRIM);
            case 1 -> q.box(x + a, y, z + 1, x + a + t, y + 1, z + 1 + depth, Quads.TRIM);
            case 2 -> q.box(x - depth, y, z + a, x, y + 1, z + a + t, Quads.TRIM);
            default -> q.box(x + 1, y, z + a, x + 1 + depth, y + 1, z + a + t, Quads.TRIM);
        }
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
        q.box(cx - rx + wd, h, cz - rz - wd / 2, cx + rx - wd, h + tall, cz - rz + wd / 2, Quads.COIL);
        q.box(cx - rx + wd, h, cz + rz - wd / 2, cx + rx - wd, h + tall, cz + rz + wd / 2, Quads.COIL);
        q.box(cx - rx - wd / 2, h, cz - rz + wd, cx - rx + wd / 2, h + tall, cz + rz - wd, Quads.COIL);
        q.box(cx + rx - wd / 2, h, cz - rz + wd, cx + rx + wd / 2, h + tall, cz + rz - wd, Quads.COIL);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                q.box(cx + sx * rx - wd * 0.8, h, cz + sz * rz - wd * 0.8, cx + sx * rx + wd * 0.8, h + tall + 0.1, cz + sz * rz + wd * 0.8, Quads.PILLAR);
            }
        }
        for (int sx = 0; sx < 2; sx++) {
            for (int sz = 0; sz < 2; sz++) {
                double px = sx == 0 ? -0.1 : w - 0.9;
                double pz = sz == 0 ? -0.1 : d - 0.9;
                q.box(px, h, pz, px + 1, h + 0.3, pz + 1, Quads.CAP);
                q.box(px + 0.25, h + 0.3, pz + 0.25, px + 0.75, h + 0.4, pz + 0.75, Quads.TRIM);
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
