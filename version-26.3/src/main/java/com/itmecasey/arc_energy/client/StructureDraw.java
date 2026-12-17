package com.itmecasey.arc_energy.client;

/**
 * Draws a formed reactor or capacitor. The casing is built from Casey's twelve full-block tiles, one chosen for each place of the box
 * the way his cube shows it: a plate with a trimmed foot at the bottom, a brass band across the middle, truss under the top, ribbed
 * pillars on the vertical edges, and a patterned top. Inside, the glowing core and its lattice are drawn per block.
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

    private StructureDraw() {
    }

    static void draw(Quads q, Shape s, float time) {
        outside(q, s);
        if (!q.glassPass) {
            floorAndCeiling(q, s);
            inside(q, s, time);
        }
    }

    private static void outside(Quads q, Shape s) {
        for (int y = 0; y < s.h(); y++) {
            for (int z = 0; z < s.d(); z++) {
                for (int x = 0; x < s.w(); x++) {
                    int k = s.kind(x, y, z);
                    if (!s.shell(k)) {
                        continue;
                    }
                    for (int f = 0; f < 6; f++) {
                        if (s.kind(x + STEP[f][0], y + STEP[f][1], z + STEP[f][2]) != -1) {
                            continue;
                        }
                        int tile = k == GLASS ? Quads.GLASS : tile(s, f, x, y, z);
                        q.side(f, x, y, z, x + 1, y + 1, z + 1, tile);
                    }
                }
            }
        }
    }

    /** Which of the twelve tiles goes on the outside of the box at this place. */
    private static int tile(Shape s, int f, int x, int y, int z) {
        int w = s.w();
        int h = s.h();
        int d = s.d();
        if (f == 4) {
            // the top: gold-cornered plate in the corners, dark octagons round the edge, a vent and a cross plate alternating inside
            boolean edgeX = x == 0 || x == w - 1;
            boolean edgeZ = z == 0 || z == d - 1;
            if (edgeX && edgeZ) {
                return Quads.C_OCTAGON_GOLD;
            }
            if (edgeX || edgeZ) {
                return Quads.C_OCTAGON;
            }
            return (x + z) % 2 == 0 ? Quads.C_CROSS : Quads.C_VENT_SQUARE;
        }
        if (f == 5) {
            return Quads.C_PLAIN;
        }
        boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
        if (corner) {
            return Quads.C_PILLAR;
        }
        if (y == 0) {
            return Quads.C_BOTTOM;
        }
        if (y == h - 1) {
            return Quads.C_TRUSS;
        }
        if (y == (h - 1) / 2) {
            return Quads.C_BAND;
        }
        int along = f < 2 ? x : z;
        return along % 3 == 1 ? Quads.C_VENT_HALF : Quads.C_PLAIN;
    }

    private static void floorAndCeiling(Quads q, Shape s) {
        if (s.w() > 2 && s.d() > 2) {
            q.side(4, 1, 1, 1, s.w() - 1, 1, s.d() - 1, Quads.DARK);
            q.side(5, 1, s.h() - 1, 1, s.w() - 1, s.h() - 1, s.d() - 1, Quads.DARK);
        }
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
