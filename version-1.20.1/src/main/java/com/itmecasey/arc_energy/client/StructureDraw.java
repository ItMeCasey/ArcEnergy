package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Kind;

/**
 * Draws a formed reactor, capacitor, or substation fitted to its exact dimensions with flush
 * Minecraft-style detailing, windows, roofs, and interior cores.
 */
final class StructureDraw {
    static final int AIR = 0, CASING = 1, GLASS = 2, COIL = 3, FRAME = 4, BUS = 5, CONTROLLER = 6;

    record Shape(int w, int h, int d, byte[] kinds, int[] windows, Kind kindType, boolean running, boolean overheated,
                 int chargeLevel, double camX, double camY, double camZ) {
        boolean capacitor() {
            return kindType == Kind.CAPACITOR;
        }

        boolean substation() {
            return kindType == Kind.SUBSTATION;
        }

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

    private static final double GLASS_INSET = 0.18;

    private StructureDraw() {
    }

    static void draw(Quads q, Shape s, float time) {
        if (s.substation()) {
            if (!q.glassPass) {
                substationBottom(q, s);
                substationRoof(q, s);
                if (s.w() >= 3 && s.h() >= 3 && s.d() >= 3) {
                    interiorShell(q, s);
                    substationInside(q, s);
                }
            }
            substationWalls(q, s);
            return;
        }
        if (!q.glassPass) {
            lowerPlinth(q, s);
            upperTruss(q, s);
            roofAndBottom(q, s);
            if (s.capacitor()) {
                capacitorRoof(q, s);
            } else {
                roofCoilRing(q, s);
            }
            interiorShell(q, s);
            if (s.capacitor()) {
                capacitorInside(q, s);
            } else {
                inside(q, s);
            }
        }
        walls(q, s);
    }

    // ------------------------------------------------------------------
    // Substation (2x2x2 .. 4x4x4): Industrial Transformer Yard
    // ------------------------------------------------------------------
    private static void substationBottom(Quads q, Shape s) {
        emitSubstationDeck(q, s, 0, 5, 0.0);
    }

    private static void emitSubstationDeck(Quads q, Shape s, int yLayer, int face, double yCoord) {
        int w = s.w(), d = s.d();
        for (int z = 0; z < d; z++) {
            int runStart = -1;
            for (int x = 0; x < w; x++) {
                int k = s.kind(x, yLayer, z);
                if (k == BUS || k == CONTROLLER) {
                    if (runStart >= 0) {
                        q.side(face, runStart, yCoord, z, x, yCoord, z + 1, Quads.DARK);
                        runStart = -1;
                    }
                    int tile = k == BUS ? Quads.PORT_REACTOR : Quads.CONSOLE_REACTOR;
                    q.fitSide(face, x, yCoord, z, x + 1, yCoord, z + 1, tile);
                } else if (runStart < 0) {
                    runStart = x;
                }
            }
            if (runStart >= 0) {
                q.side(face, runStart, yCoord, z, w, yCoord, z + 1, Quads.DARK);
            }
        }
    }

    private static void substationWalls(Quads q, Shape s) {
        int w = s.w(), h = s.h(), d = s.d();
        int save = q.light;
        for (int f = 0; f < 4; f++) {
            int uLen = f < 2 ? w : d;
            for (int y = 0; y < h; y++) {
                for (int u = 0; u < uLen; u++) {
                    int k = wallKind(s, f, u, y);
                    if (q.glassPass) {
                        if (k == GLASS) {
                            emitWallQuad(q, f, w, d, u, y, u + 1.0, y + 1.0, GLASS_INSET, Quads.GLASS);
                        }
                        continue;
                    }
                    if (k == GLASS) {
                        double bz = 0.09;
                        emitWallFront(q, f, w, d, u, y + 1.0 - bz, u + 1.0, y + 1.0, -0.02, Quads.TRIM_H);
                        emitWallFront(q, f, w, d, u, y, u + 1.0, y + bz, -0.02, Quads.TRIM_H);
                        emitWallFront(q, f, w, d, u, y + bz, u + bz, y + 1.0 - bz, -0.02, Quads.TRIM_V);
                        emitWallFront(q, f, w, d, u + 1.0 - bz, y + bz, u + 1.0, y + 1.0 - bz, -0.02, Quads.TRIM_V);
                        if (s.running()) {
                            q.light = Quads.FULL_BRIGHT;
                        }
                        emitWallFront(q, f, w, d, u + bz, y + 1.0 - bz - 0.04, u + 1.0 - bz, y + 1.0 - bz, 0.02, Quads.FRAME_CYAN);
                        emitWallFront(q, f, w, d, u + bz, y + bz, u + 1.0 - bz, y + bz + 0.04, 0.02, Quads.FRAME_CYAN);
                        q.light = save;
                        // Dark window reveals back to inner plane
                        switch (f) {
                            case 0 -> {
                                q.side(3, u, y, GLASS_INSET, u, y + 1.0, 1.0, Quads.DARK);
                                q.side(2, u + 1.0, y, GLASS_INSET, u + 1.0, y + 1.0, 1.0, Quads.DARK);
                                q.side(4, u, y, GLASS_INSET, u + 1.0, y, 1.0, Quads.DARK);
                                q.side(5, u, y + 1.0, GLASS_INSET, u + 1.0, y + 1.0, 1.0, Quads.DARK);
                            }
                            case 1 -> {
                                q.side(3, u, y, d - 1.0, u, y + 1.0, d - GLASS_INSET, Quads.DARK);
                                q.side(2, u + 1.0, y, d - 1.0, u + 1.0, y + 1.0, d - GLASS_INSET, Quads.DARK);
                                q.side(4, u, y, d - 1.0, u + 1.0, y, d - GLASS_INSET, Quads.DARK);
                                q.side(5, u, y + 1.0, d - 1.0, u + 1.0, y + 1.0, d - GLASS_INSET, Quads.DARK);
                            }
                            case 2 -> {
                                q.side(1, GLASS_INSET, y, u, 1.0, y + 1.0, u, Quads.DARK);
                                q.side(0, GLASS_INSET, y, u + 1.0, 1.0, y + 1.0, u + 1.0, Quads.DARK);
                                q.side(4, GLASS_INSET, y, u, 1.0, y, u + 1.0, Quads.DARK);
                                q.side(5, GLASS_INSET, y + 1.0, u, 1.0, y + 1.0, u + 1.0, Quads.DARK);
                            }
                            default -> {
                                q.side(1, w - 1.0, y, u, w - GLASS_INSET, y + 1.0, u, Quads.DARK);
                                q.side(0, w - 1.0, y, u + 1.0, w - GLASS_INSET, y + 1.0, u + 1.0, Quads.DARK);
                                q.side(4, w - 1.0, y, u, w - GLASS_INSET, y, u + 1.0, Quads.DARK);
                                q.side(5, w - 1.0, y + 1.0, u, w - GLASS_INSET, y + 1.0, u + 1.0, Quads.DARK);
                            }
                        }
                        continue;
                    }
                    int tile = k == CONTROLLER ? Quads.CONSOLE_REACTOR : k == BUS ? Quads.PORT_REACTOR : Quads.PLATE;
                    emitWallQuad(q, f, w, d, u, y, u + 1.0, y + 1.0, 0.0, tile);
                    if (k == CASING && y >= 1 && y < h - 1 && (u > 0 && u < uLen - 1 || w >= 3)) {
                        drawVentBay(q, f, w, d, u + 0.16, y + 0.18, u + 0.84, y + 0.82);
                    }
                }
            }
            if (q.glassPass) {
                continue;
            }
            // Slim amber/dark-steel HV top & bottom perimeter curb bands (trimmed between corner posts)
            double bandH = 0.13;
            double depth = -0.022;
            double p = 0.13;
            emitWallFront(q, f, w, d, p, 0.0, uLen - p, bandH, depth, Quads.BAND);
            emitWallHoriz(q, f, w, d, p, bandH, uLen - p, depth, 0.0, true, Quads.BAND);
            emitWallFront(q, f, w, d, p, h - bandH, uLen - p, h, depth, Quads.BAND);
            emitWallHoriz(q, f, w, d, p, h - bandH, uLen - p, depth, 0.0, false, Quads.BAND);
            emitWallHoriz(q, f, w, d, p, h, uLen - p, depth, 0.0, true, Quads.BAND);
        }
        if (q.glassPass) {
            return;
        }
        // Slim corner steel angle-iron posts at all 4 vertical edges
        double p = 0.13;
        double out = 0.028;
        double[][] corners = {{0, 0, -1, -1}, {w, 0, 1, -1}, {0, d, -1, 1}, {w, d, 1, 1}};
        for (double[] c : corners) {
            double x0 = c[2] < 0 ? c[0] - out : c[0] - p;
            double x1 = c[2] < 0 ? c[0] + p : c[0] + out;
            double z0 = c[3] < 0 ? c[1] - out : c[1] - p;
            double z1 = c[3] < 0 ? c[1] + p : c[1] + out;
            for (int f = 0; f < 4; f++) {
                q.side(f, x0, 0.0, z0, x1, h, z1, Quads.TRIM_V);
            }
            // Exterior-only L-shaped overhang caps strictly outside [0..w] x [0..d]
            double xOut0 = c[2] < 0 ? c[0] - out : c[0];
            double xOut1 = c[2] < 0 ? c[0] : c[0] + out;
            double xIn0  = c[2] < 0 ? c[0] : c[0] - p;
            double xIn1  = c[2] < 0 ? c[0] + p : c[0];
            double zOut0 = c[3] < 0 ? c[1] - out : c[1];
            double zOut1 = c[3] < 0 ? c[1] : c[1] + out;
            q.side(4, xOut0, h, z0, xOut1, h, z1, Quads.DARK);
            q.side(4, xIn0, h, zOut0, xIn1, h, zOut1, Quads.DARK);
            q.side(5, xOut0, 0.0, z0, xOut1, 0.0, z1, Quads.DARK);
            q.side(5, xIn0, 0.0, zOut0, xIn1, 0.0, zOut1, Quads.DARK);
        }
    }

    private static void substationRoof(Quads q, Shape s) {
        int w = s.w(), h = s.h(), d = s.d();
        double cx = w * 0.5, cz = d * 0.5;
        int save = q.light;
        int saveColor = q.color;
        int glowTile = s.running() ? Quads.CYAN : Quads.OFF;
        int glowColor = s.running() ? 0xFFFFFFFF : 0xFF566674;

        // Heavy dark-steel roof deck (with bus/controller port textures) + slim amber HV perimeter rail
        emitSubstationDeck(q, s, h - 1, 4, h);
        double r0 = 0.03, railW = 0.14, railH = h + 0.12;
        for (int f = 0; f < 5; f++) {
            q.side(f, r0, h, r0, w - r0, railH, r0 + railW, Quads.BAND);
            q.side(f, r0, h, d - r0 - railW, w - r0, railH, d - r0, Quads.BAND);
            q.side(f, r0, h, r0 + railW, r0 + railW, railH, d - r0 - railW, Quads.BAND);
            q.side(f, w - r0 - railW, h, r0 + railW, w - r0, railH, d - r0 - railW, Quads.BAND);
        }

        // Central Ceramic Insulator Arrester Tower (receiver orb centered at h + 1.55)
        for (int f = 0; f < 5; f++) {
            q.side(f, cx - 0.44, h, cz - 0.44, cx + 0.44, h + 0.25, cz + 0.44, Quads.PLATE_TRIM);
        }
        double[][] stack = {
                {0.25, 0.45, 0.34, Quads.COIL_H},
                {0.45, 0.55, 0.22, Quads.TRIM_H},
                {0.55, 0.75, 0.34, Quads.COIL_H},
                {0.75, 0.85, 0.22, Quads.TRIM_H},
                {0.85, 1.05, 0.34, Quads.COIL_H},
                {1.05, 1.25, 0.22, Quads.TRIM_H},
        };
        for (double[] ring : stack) {
            double r = ring[2];
            for (int f = 0; f < 5; f++) {
                q.side(f, cx - r, h + ring[0], cz - r, cx + r, h + ring[1], cz + r, (int) ring[3]);
            }
        }
        // Amber collector ring
        for (int f = 0; f < 5; f++) {
            q.side(f, cx - 0.32, h + 1.25, cz - 0.32, cx + 0.32, h + 1.38, cz + 0.32, Quads.BAND);
        }
        // Glowing electric-teal receiver orb (exact center h + 1.55)
        if (s.running()) {
            q.light = Quads.FULL_BRIGHT;
        }
        q.color = glowColor;
        for (int f = 0; f < 5; f++) {
            q.side(f, cx - 0.17, h + 1.38, cz - 0.17, cx + 0.17, h + 1.72, cz + 0.17, glowTile);
        }
        q.light = save;
        q.color = saveColor;

        // Flanking ceramic bushings wired to the central collector ring
        double[][] bushings;
        if (w <= 2 && d <= 2) {
            bushings = new double[][] {{0.45, cz}, {w - 0.45, cz}};
        } else {
            bushings = new double[][] {{0.55, 0.55}, {w - 0.55, 0.55}, {0.55, d - 0.55}, {w - 0.55, d - 0.55}};
        }
        for (double[] b : bushings) {
            double bx = b[0], bz = b[1];
            int bxCell = com.itmecasey.arc_energy.Java17.clamp((int) Math.floor(bx), 0, w - 1);
            int bzCell = com.itmecasey.arc_energy.Java17.clamp((int) Math.floor(bz), 0, d - 1);
            if (s.kind(bxCell, h - 1, bzCell) == BUS) {
                continue;
            }
            for (int f = 0; f < 5; f++) {
                q.side(f, bx - 0.22, h, bz - 0.22, bx + 0.22, h + 0.18, bz + 0.22, Quads.DARK);
                q.side(f, bx - 0.16, h + 0.18, bz - 0.16, bx + 0.16, h + 0.72, bz + 0.16, Quads.COIL_H);
            }
            if (s.running()) {
                q.light = Quads.FULL_BRIGHT;
            }
            q.color = glowColor;
            for (int f = 0; f < 5; f++) {
                q.side(f, bx - 0.10, h + 0.72, bz - 0.10, bx + 0.10, h + 0.86, bz + 0.10, Quads.AMBER);
            }
            q.light = save;
            q.color = saveColor;
            diagConduit(q, bx, h + 0.70, bz, cx, h + 1.30, cz, 0.055);
        }
    }

    private static void substationInside(Quads q, Shape s) {
        int light = q.light;
        int color = q.color;
        int lit = s.running() ? 0xFFFFFFFF : 0xFF566674;
        for (int y = 1; y < s.h() - 1; y++) {
            for (int z = 1; z < s.d() - 1; z++) {
                for (int x = 1; x < s.w() - 1; x++) {
                    int k = s.kind(x, y, z);
                    if (!linked(k)) {
                        continue;
                    }
                    if (k == COIL) {
                        boolean below = s.kind(x, y - 1, z) == COIL;
                        if (!below) {
                            int yTop = y + 1;
                            while (yTop < s.h() - 1 && s.kind(x, yTop, z) == COIL) {
                                yTop++;
                            }
                            q.box(x + 0.14, y, z + 0.14, x + 0.86, y + 0.12, z + 0.86, Quads.TRIM_H);
                            q.box(x + 0.14, yTop - 0.12, z + 0.14, x + 0.86, yTop, z + 0.86, Quads.TRIM_H);
                            int save = q.light;
                            q.light = Quads.FULL_BRIGHT;
                            q.color = lit;
                            for (int f = 0; f < 4; f++) {
                                q.side(f, x + 0.28, y + 0.12, z + 0.28, x + 0.72, yTop - 0.12, z + 0.72, Quads.CYAN);
                            }
                            q.light = save;
                            q.color = 0xFFFFFFFF;
                        }
                        for (int f = 0; f < 6; f++) {
                            q.side(f, x + 0.20, y + 0.28, z + 0.20, x + 0.80, y + 0.42, z + 0.80, Quads.BAND);
                            q.side(f, x + 0.20, y + 0.58, z + 0.20, x + 0.80, y + 0.72, z + 0.80, Quads.BAND);
                        }
                        arms(q, s, x, y, z, 0.80, Quads.BAND);
                    } else {
                        node(q, s, x, y, z, Quads.AMBER, lit);
                    }
                }
            }
        }
        q.light = light;
        q.color = color;
    }

    // ------------------------------------------------------------------
    // 1. Lower plinth (y = 0 .. 1): flush corner feet + solid 16x16 plinth blocks
    // ------------------------------------------------------------------
    private static void lowerPlinth(Quads q, Shape s) {
        emitBandRow(q, s, 0, Quads.PLINTH_SIDE);
    }

    // ------------------------------------------------------------------
    // 2. Upper truss (y = h - 1 .. h): flush corner caps + solid 16x16 upper truss blocks
    // ------------------------------------------------------------------
    private static void upperTruss(Quads q, Shape s) {
        emitBandRow(q, s, s.h() - 1, Quads.UPPER_TRUSS_SIDE);
    }

    private static void emitBandRow(Quads q, Shape s, int y, int midTile) {
        int w = s.w(), d = s.d();
        int portTile = s.capacitor() ? Quads.PORT_CAPACITOR : Quads.PORT_REACTOR;
        int consoleTile = s.capacitor() ? Quads.CONSOLE_CAPACITOR : Quads.CONSOLE_REACTOR;
        double y0 = y, y1 = y + 1.0;
        for (int f = 0; f < 4; f++) {
            int uLen = f < 2 ? w : d;
            int runStart = -1;
            for (int u = 0; u < uLen; u++) {
                int k = wallKind(s, f, u, y);
                boolean corner = u == 0 || u == uLen - 1;
                if (k == BUS || k == CONTROLLER || corner) {
                    if (runStart >= 0) {
                        emitWallQuad(q, f, w, d, runStart, y0, u, y1, 0.0, midTile);
                        runStart = -1;
                    }
                    int tile = k == BUS ? portTile : k == CONTROLLER ? consoleTile : Quads.PILLAR_END;
                    emitWallQuad(q, f, w, d, u, y0, u + 1.0, y1, 0.0, tile);
                } else if (runStart < 0) {
                    runStart = u;
                }
            }
            if (runStart >= 0) {
                emitWallQuad(q, f, w, d, runStart, y0, uLen, y1, 0.0, midTile);
            }
        }
    }

    // ------------------------------------------------------------------
    // 3. Flush corner columns, wall armor, brass bands, vent bays, window bezels, flat console & ports
    // ------------------------------------------------------------------
    private static void walls(Quads q, Shape s) {
        int w = s.w(), h = s.h(), d = s.d();
        int frameTile = s.capacitor() ? Quads.FRAME_CYAN : Quads.FRAME_AMBER;
        int consoleTile = s.capacitor() ? Quads.CONSOLE_CAPACITOR : Quads.CONSOLE_REACTOR;
        int portTile = s.capacitor() ? Quads.PORT_CAPACITOR : Quads.PORT_REACTOR;
        int midY = h / 2;

        for (int f = 0; f < 4; f++) {
            int uLen = f < 2 ? w : d;

            // Compute contiguous glass bounding box on face f
            int gU0 = Integer.MAX_VALUE, gV0 = Integer.MAX_VALUE, gU1 = Integer.MIN_VALUE, gV1 = Integer.MIN_VALUE;
            for (int y = 1; y < h - 1; y++) {
                for (int u = 1; u < uLen - 1; u++) {
                    if (wallKind(s, f, u, y) == GLASS) {
                        gU0 = Math.min(gU0, u);
                        gV0 = Math.min(gV0, y);
                        gU1 = Math.max(gU1, u + 1);
                        gV1 = Math.max(gV1, y + 1);
                    }
                }
            }
            boolean hasWin = gU1 > gU0 && gV1 > gV0;

            if (q.glassPass) {
                if (hasWin) {
                    for (int y = gV0; y < gV1; y++) {
                        for (int u = gU0; u < gU1; u++) {
                            if (wallKind(s, f, u, y) == GLASS) {
                                emitWallQuad(q, f, w, d, u, y, u + 1.0, y + 1.0, GLASS_INSET, Quads.GLASS);
                            }
                        }
                    }
                }
                continue;
            }

            // Opaque wall cells (y = 1 .. h - 2): check bus/controller first, then corner columns, then armor
            for (int y = 1; y < h - 1; y++) {
                for (int u = 0; u < uLen; u++) {
                    int k = wallKind(s, f, u, y);
                    if (k == CONTROLLER) {
                        emitWallQuad(q, f, w, d, u, y, u + 1.0, y + 1.0, 0.0, consoleTile);
                        continue;
                    }
                    if (k == BUS) {
                        emitWallQuad(q, f, w, d, u, y, u + 1.0, y + 1.0, 0.0, portTile);
                        continue;
                    }
                    if (u == 0 || u == uLen - 1) {
                        int colTile = (y == midY) ? Quads.PILLAR_MID : Quads.PILLAR_FACE;
                        emitWallQuad(q, f, w, d, u, y, u + 1.0, y + 1.0, 0.0, colTile);
                        continue;
                    }
                    if (k == GLASS || !s.shell(k)) {
                        continue;
                    }
                    emitWallQuad(q, f, w, d, u, y, u + 1.0, y + 1.0, 0.0, Quads.PLATE);
                }
            }

            // Two unbroken brass girder bands cleanly capped between corner columns
            if (uLen > 2) {
                double bandLowY = hasWin ? Math.max(1.04, gV0 - 0.20) : 1.84;
                double bandHighY = hasWin ? Math.min(h - 1.24, gV1) : h - 2.04;
                emitWallFront(q, f, w, d, 1.0, bandLowY, uLen - 1.0, bandLowY + 0.20, -0.03, Quads.BAND);
                emitWallHoriz(q, f, w, d, 1.0, bandLowY + 0.20, uLen - 1.0, -0.03, 0.0, true, Quads.BAND);
                emitWallHoriz(q, f, w, d, 1.0, bandLowY, uLen - 1.0, -0.03, 0.0, false, Quads.BAND);
                emitWallVertEdge(q, f, w, d, 1.0, bandLowY, bandLowY + 0.20, -0.03, 0.0, false, Quads.BAND);
                emitWallVertEdge(q, f, w, d, uLen - 1.0, bandLowY, bandLowY + 0.20, -0.03, 0.0, true, Quads.BAND);

                emitWallFront(q, f, w, d, 1.0, bandHighY, uLen - 1.0, bandHighY + 0.20, -0.03, Quads.BAND);
                emitWallHoriz(q, f, w, d, 1.0, bandHighY + 0.20, uLen - 1.0, -0.03, 0.0, true, Quads.BAND);
                emitWallHoriz(q, f, w, d, 1.0, bandHighY, uLen - 1.0, -0.03, 0.0, false, Quads.BAND);
                emitWallVertEdge(q, f, w, d, 1.0, bandHighY, bandHighY + 0.20, -0.03, 0.0, false, Quads.BAND);
                emitWallVertEdge(q, f, w, d, uLen - 1.0, bandHighY, bandHighY + 0.20, -0.03, 0.0, true, Quads.BAND);
            }

            // Recessed louvered vent bays (or live charge bars on capacitor) & seamless merged window bezel
            if (hasWin) {
                emitWindowReveals(q, f, w, d, h, gU0, gV0, gU1, gV1);
                if (gU0 >= 2 && spanIsCasing(s, f, 1, gU0 - 1, gV0, gV1 - 1)) {
                    double bx0 = Math.max(1.12, gU0 - 0.84), bx1 = gU0 - 0.14;
                    if (s.capacitor()) {
                        drawChargeBar(q, f, w, d, bx0, gV0 + 0.06, bx1, gV1 - 0.06, s.chargeLevel());
                    } else {
                        drawVentBay(q, f, w, d, bx0, gV0 + 0.06, bx1, gV1 - 0.06);
                    }
                }
                if (uLen - gU1 >= 2 && spanIsCasing(s, f, gU1, uLen - 2, gV0, gV1 - 1)) {
                    double bx0 = gU1 + 0.14, bx1 = Math.min(uLen - 1.12, gU1 + 0.84);
                    if (s.capacitor()) {
                        drawChargeBar(q, f, w, d, bx0, gV0 + 0.06, bx1, gV1 - 0.06, s.chargeLevel());
                    } else {
                        drawVentBay(q, f, w, d, bx0, gV0 + 0.06, bx1, gV1 - 0.06);
                    }
                }
                double ventTopLo = Math.min(h - 1.24, gV1) + 0.25;
                double ventTopHi = h - 1.06;
                if (ventTopHi - ventTopLo >= 0.45 && spanIsCasing(s, f, gU0, gU1 - 1, (int) Math.floor(ventTopLo), h - 2)) {
                    if (s.capacitor()) {
                        drawStatusStrip(q, f, w, d, gU0 + 0.15, ventTopLo, gU1 - 0.15, ventTopHi, s.running(), s.chargeLevel());
                    } else {
                        drawVentBay(q, f, w, d, gU0 + 0.15, ventTopLo, gU1 - 0.15, ventTopHi);
                    }
                }

                // Merged window bezel (front + inner-opening faces + outer rim edge caps)
                double bz = 0.12;
                double in = 0.05;
                emitWallFront(q, f, w, d, gU0 - bz, gV1 - bz, gU1 + bz, gV1, -0.03, Quads.TRIM_H);
                emitWallHoriz(q, f, w, d, gU0 - bz, gV1 - bz, gU1 + bz, -0.03, GLASS_INSET, false, Quads.TRIM_H);
                emitWallHoriz(q, f, w, d, gU0 - bz, gV1, gU1 + bz, -0.03, 0.0, true, Quads.TRIM_H);
                emitWallFront(q, f, w, d, gU0 - bz, gV0, gU1 + bz, gV0 + bz, -0.03, Quads.TRIM_H);
                emitWallHoriz(q, f, w, d, gU0 - bz, gV0 + bz, gU1 + bz, -0.03, GLASS_INSET, true, Quads.TRIM_H);
                emitWallHoriz(q, f, w, d, gU0 - bz, gV0, gU1 + bz, -0.03, 0.0, false, Quads.TRIM_H);
                emitWallFront(q, f, w, d, gU0 - bz, gV0 + bz, gU0, gV1 - bz, -0.03, Quads.TRIM_V);
                emitWallVertEdge(q, f, w, d, gU0, gV0 + bz, gV1 - bz, -0.03, GLASS_INSET, true, Quads.TRIM_V);
                emitWallVertEdge(q, f, w, d, gU0 - bz, gV0, gV1, -0.03, 0.0, false, Quads.TRIM_V);
                emitWallFront(q, f, w, d, gU1, gV0 + bz, gU1 + bz, gV1 - bz, -0.03, Quads.TRIM_V);
                emitWallVertEdge(q, f, w, d, gU1, gV0 + bz, gV1 - bz, -0.03, GLASS_INSET, false, Quads.TRIM_V);
                emitWallVertEdge(q, f, w, d, gU1 + bz, gV0, gV1, -0.03, 0.0, true, Quads.TRIM_V);

                // Glowing inner accent frame (front + inner faces only)
                int save = q.light;
                if (s.capacitor() || s.running()) {
                    q.light = Quads.FULL_BRIGHT;
                }
                emitWallFront(q, f, w, d, gU0, gV1 - bz - in, gU1, gV1 - bz, 0.04, frameTile);
                emitWallHoriz(q, f, w, d, gU0, gV1 - bz - in, gU1, 0.04, GLASS_INSET, false, frameTile);
                emitWallFront(q, f, w, d, gU0, gV0 + bz, gU1, gV0 + bz + in, 0.04, frameTile);
                emitWallHoriz(q, f, w, d, gU0, gV0 + bz + in, gU1, 0.04, GLASS_INSET, true, frameTile);
                emitWallFront(q, f, w, d, gU0, gV0 + bz + in, gU0 + in, gV1 - bz - in, 0.04, frameTile);
                emitWallVertEdge(q, f, w, d, gU0 + in, gV0 + bz + in, gV1 - bz - in, 0.04, GLASS_INSET, true, frameTile);
                emitWallFront(q, f, w, d, gU1 - in, gV0 + bz + in, gU1, gV1 - bz - in, 0.04, frameTile);
                emitWallVertEdge(q, f, w, d, gU1 - in, gV0 + bz + in, gV1 - bz - in, 0.04, GLASS_INSET, false, frameTile);
                q.light = save;
            }
        }
    }

    private static void emitWindowReveals(Quads q, int f, int w, int d, int h, int gU0, int gV0, int gU1, int gV1) {
        switch (f) {
            case 0 -> {
                q.side(3, gU0, gV0, GLASS_INSET, gU0, gV1, 1.0, Quads.DARK);
                q.side(2, gU1, gV0, GLASS_INSET, gU1, gV1, 1.0, Quads.DARK);
                if (gV0 > 1) {
                    q.side(4, gU0, gV0, GLASS_INSET, gU1, gV0, 1.0, Quads.DARK);
                }
                if (gV1 < h - 1) {
                    q.side(5, gU0, gV1, GLASS_INSET, gU1, gV1, 1.0, Quads.DARK);
                }
            }
            case 1 -> {
                q.side(3, gU0, gV0, d - 1.0, gU0, gV1, d - GLASS_INSET, Quads.DARK);
                q.side(2, gU1, gV0, d - 1.0, gU1, gV1, d - GLASS_INSET, Quads.DARK);
                if (gV0 > 1) {
                    q.side(4, gU0, gV0, d - 1.0, gU1, gV0, d - GLASS_INSET, Quads.DARK);
                }
                if (gV1 < h - 1) {
                    q.side(5, gU0, gV1, d - 1.0, gU1, gV1, d - GLASS_INSET, Quads.DARK);
                }
            }
            case 2 -> {
                q.side(1, GLASS_INSET, gV0, gU0, 1.0, gV1, gU0, Quads.DARK);
                q.side(0, GLASS_INSET, gV0, gU1, 1.0, gV1, gU1, Quads.DARK);
                if (gV0 > 1) {
                    q.side(4, GLASS_INSET, gV0, gU0, 1.0, gV0, gU1, Quads.DARK);
                }
                if (gV1 < h - 1) {
                    q.side(5, GLASS_INSET, gV1, gU0, 1.0, gV1, gU1, Quads.DARK);
                }
            }
            default -> {
                q.side(1, w - 1.0, gV0, gU0, w - GLASS_INSET, gV1, gU0, Quads.DARK);
                q.side(0, w - 1.0, gV0, gU1, w - GLASS_INSET, gV1, gU1, Quads.DARK);
                if (gV0 > 1) {
                    q.side(4, w - 1.0, gV0, gU0, w - GLASS_INSET, gV0, gU1, Quads.DARK);
                }
                if (gV1 < h - 1) {
                    q.side(5, w - 1.0, gV1, gU0, w - GLASS_INSET, gV1, gU1, Quads.DARK);
                }
            }
        }
    }

    private static void drawVentBay(Quads q, int f, int w, int d, double u0, double v0, double u1, double v1) {
        if (u1 - u0 < 0.30 || v1 - v0 < 0.30) {
            return;
        }
        double b = 0.06;
        emitWallQuad(q, f, w, d, u0 + b, v0 + b, u1 - b, v1 - b, -0.008, Quads.VENT_SLATS);
        // Outer bezel frame: front + outer edge faces only (buried back faces skipped)
        emitWallFront(q, f, w, d, u0, v1 - b, u1, v1, -0.035, Quads.TRIM_H);
        emitWallHoriz(q, f, w, d, u0, v1, u1, -0.035, 0.0, true, Quads.TRIM_H);
        emitWallFront(q, f, w, d, u0, v0, u1, v0 + b, -0.035, Quads.TRIM_H);
        emitWallHoriz(q, f, w, d, u0, v0, u1, -0.035, 0.0, false, Quads.TRIM_H);
        emitWallFront(q, f, w, d, u0, v0 + b, u0 + b, v1 - b, -0.035, Quads.TRIM_V);
        emitWallVertEdge(q, f, w, d, u0, v0, v1, -0.035, 0.0, false, Quads.TRIM_V);
        emitWallFront(q, f, w, d, u1 - b, v0 + b, u1, v1 - b, -0.035, Quads.TRIM_V);
        emitWallVertEdge(q, f, w, d, u1, v0, v1, -0.035, 0.0, true, Quads.TRIM_V);
    }

    private static void drawChargeBar(Quads q, int f, int w, int d, double u0, double v0, double u1, double v1, int chargeLevel) {
        if (u1 - u0 < 0.30 || v1 - v0 < 0.60) {
            return;
        }
        double b = 0.06;
        emitWallQuad(q, f, w, d, u0 + b, v0 + b, u1 - b, v1 - b, -0.008, Quads.DARK);
        emitWallFront(q, f, w, d, u0, v1 - b, u1, v1, -0.035, Quads.TRIM_H);
        emitWallHoriz(q, f, w, d, u0, v1, u1, -0.035, 0.0, true, Quads.TRIM_H);
        emitWallFront(q, f, w, d, u0, v0, u1, v0 + b, -0.035, Quads.TRIM_H);
        emitWallHoriz(q, f, w, d, u0, v0, u1, -0.035, 0.0, false, Quads.TRIM_H);
        emitWallFront(q, f, w, d, u0, v0 + b, u0 + b, v1 - b, -0.035, Quads.TRIM_V);
        emitWallVertEdge(q, f, w, d, u0, v0, v1, -0.035, 0.0, false, Quads.TRIM_V);
        emitWallFront(q, f, w, d, u1 - b, v0 + b, u1, v1 - b, -0.035, Quads.TRIM_V);
        emitWallVertEdge(q, f, w, d, u1, v0, v1, -0.035, 0.0, true, Quads.TRIM_V);

        double innerU0 = u0 + b + 0.04;
        double innerU1 = u1 - b - 0.04;
        double innerV0 = v0 + b + 0.04;
        double innerV1 = v1 - b - 0.04;
        double step = (innerV1 - innerV0) / 8.0;
        double gap = Math.min(0.03, step * 0.22);
        int save = q.light;
        for (int seg = 0; seg < 8; seg++) {
            double sv0 = innerV0 + seg * step + gap * 0.5;
            double sv1 = innerV0 + (seg + 1) * step - gap * 0.5;
            if (seg < chargeLevel) {
                q.light = Quads.FULL_BRIGHT;
                int tile = (seg == 7 && chargeLevel == 8) ? Quads.CYAN : Quads.VIOLET;
                emitWallQuad(q, f, w, d, innerU0, sv0, innerU1, sv1, -0.015, tile);
            } else {
                q.light = save;
                emitWallQuad(q, f, w, d, innerU0, sv0, innerU1, sv1, -0.015, Quads.OFF);
            }
        }
        q.light = save;
    }

    private static void drawStatusStrip(Quads q, int f, int w, int d, double u0, double v0, double u1, double v1,
                                        boolean running, int chargeLevel) {
        if (u1 - u0 < 0.40 || v1 - v0 < 0.28) {
            return;
        }
        double b = 0.06;
        emitWallQuad(q, f, w, d, u0 + b, v0 + b, u1 - b, v1 - b, -0.008, Quads.DARK);
        emitWallFront(q, f, w, d, u0, v1 - b, u1, v1, -0.035, Quads.TRIM_H);
        emitWallHoriz(q, f, w, d, u0, v1, u1, -0.035, 0.0, true, Quads.TRIM_H);
        emitWallFront(q, f, w, d, u0, v0, u1, v0 + b, -0.035, Quads.TRIM_H);
        emitWallHoriz(q, f, w, d, u0, v0, u1, -0.035, 0.0, false, Quads.TRIM_H);
        emitWallFront(q, f, w, d, u0, v0 + b, u0 + b, v1 - b, -0.035, Quads.TRIM_V);
        emitWallVertEdge(q, f, w, d, u0, v0, v1, -0.035, 0.0, false, Quads.TRIM_V);
        emitWallFront(q, f, w, d, u1 - b, v0 + b, u1, v1 - b, -0.035, Quads.TRIM_V);
        emitWallVertEdge(q, f, w, d, u1, v0, v1, -0.035, 0.0, true, Quads.TRIM_V);

        int save = q.light;
        int tile = Quads.OFF;
        if (running) {
            q.light = Quads.FULL_BRIGHT;
            tile = chargeLevel >= 7 ? Quads.CYAN : Quads.VIOLET;
        }
        emitWallQuad(q, f, w, d, u0 + b + 0.05, v0 + b + 0.04, u1 - b - 0.05, v1 - b - 0.04, -0.015, tile);
        q.light = save;
    }

    private static boolean spanIsCasing(Shape s, int f, int uMin, int uMax, int vMin, int vMax) {
        for (int v = vMin; v <= vMax; v++) {
            for (int u = uMin; u <= uMax; u++) {
                if (wallKind(s, f, u, v) != CASING) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int wallKind(Shape s, int f, int u, int y) {
        if (y < 0 || y >= s.h()) {
            return -1;
        }
        int x = f == 0 || f == 1 ? u : (f == 2 ? 0 : s.w() - 1);
        int z = f == 2 || f == 3 ? u : (f == 0 ? 0 : s.d() - 1);
        return s.kind(x, y, z);
    }

    // ------------------------------------------------------------------
    // Wall coordinate helpers (minimal-face emitters)
    // ------------------------------------------------------------------
    private static void emitWallQuad(Quads q, int f, int w, int d, double u0, double v0, double u1, double v1, double inset, int tile) {
        switch (f) {
            case 0 -> q.side(0, u0, v0, inset, u1, v1, inset, tile);
            case 1 -> q.side(1, u0, v0, d - inset, u1, v1, d - inset, tile);
            case 2 -> q.side(2, inset, v0, u0, inset, v1, u1, tile);
            case 3 -> q.side(3, w - inset, v0, u0, w - inset, v1, u1, tile);
        }
    }

    private static void emitWallFront(Quads q, int f, int w, int d, double u0, double v0, double u1, double v1, double depth, int tile) {
        emitWallQuad(q, f, w, d, u0, v0, u1, v1, depth, tile);
    }

    private static void emitWallHoriz(Quads q, int f, int w, int d, double u0, double v, double u1, double d0, double d1, boolean up, int tile) {
        int face = up ? 4 : 5;
        switch (f) {
            case 0 -> q.side(face, u0, v, d0, u1, v, d1, tile);
            case 1 -> q.side(face, u0, v, d - d1, u1, v, d - d0, tile);
            case 2 -> q.side(face, d0, v, u0, d1, v, u1, tile);
            case 3 -> q.side(face, w - d1, v, u0, w - d0, v, u1, tile);
        }
    }

    private static void emitWallVertEdge(Quads q, int f, int w, int d, double u, double v0, double v1, double d0, double d1, boolean posU, int tile) {
        switch (f) {
            case 0 -> q.side(posU ? 3 : 2, u, v0, d0, u, v1, d1, tile);
            case 1 -> q.side(posU ? 3 : 2, u, v0, d - d1, u, v1, d - d0, tile);
            case 2 -> q.side(posU ? 1 : 0, d0, v0, u, d1, v1, u, tile);
            case 3 -> q.side(posU ? 1 : 0, w - d1, v0, u, w - d0, v1, u, tile);
        }
    }

    // ------------------------------------------------------------------
    // 4. Roof & bottom floor (flush corners + flat 1-quad glowing louver pads)
    // ------------------------------------------------------------------
    private static void roofAndBottom(Quads q, Shape s) {
        int w = s.w(), h = s.h(), d = s.d();
        int padTile = s.running() ? (s.capacitor() ? Quads.PAD_VIOLET : Quads.PAD_CYAN) : Quads.OFF;
        int portTile = s.capacitor() ? Quads.PORT_CAPACITOR : Quads.PORT_REACTOR;
        int consoleTile = s.capacitor() ? Quads.CONSOLE_CAPACITOR : Quads.CONSOLE_REACTOR;

        emitDeck(q, s, h - 1, 4, h, portTile, consoleTile, true);
        emitDeck(q, s, 0, 5, 0, portTile, consoleTile, false);

        // Flat 1-quad glowing roof louver pads centered between 0.0 outer edge and 1.04 coil curb (skip cardinal feeder pipe cells and buses/controllers)
        for (int z = 0; z < d; z++) {
            for (int x = 0; x < w; x++) {
                if (s.kind(x, h - 1, z) != CASING) {
                    continue;
                }
                boolean edgeX = x == 0 || x == w - 1;
                boolean edgeZ = z == 0 || z == d - 1;
                if (!(edgeX ^ edgeZ) || ((x + z) % 2 != 0)) {
                    continue;
                }
                if ((edgeZ && x == w / 2) || (edgeX && z == d / 2)) {
                    continue;
                }
                int save = q.light;
                if (s.running()) {
                    q.light = Quads.FULL_BRIGHT;
                }
                if (edgeZ) {
                    double x0 = x + 0.18, x1 = x + 0.82;
                    double z0 = z == 0 ? 0.22 : d - 0.78;
                    double z1 = z == 0 ? 0.78 : d - 0.22;
                    q.quad(x0, h + 0.01, z1, x1, h + 0.01, z1, x1, h + 0.01, z0, x0, h + 0.01, z0, 0f, 1f, 0f, 1.0, 1.0, padTile);
                } else {
                    double x0 = x == 0 ? 0.22 : w - 0.78;
                    double x1 = x == 0 ? 0.78 : w - 0.22;
                    double z0 = z + 0.18, z1 = z + 0.82;
                    q.quad(x0, h + 0.01, z0, x0, h + 0.01, z1, x1, h + 0.01, z1, x1, h + 0.01, z0, 0f, 1f, 0f, 1.0, 1.0, padTile);
                }
                q.light = save;
            }
        }
    }

    // ------------------------------------------------------------------
    // 5. Clamped toroidal copper roof coil ring + 4 sloped copper feeder struts
    // ------------------------------------------------------------------
    private static void roofCoilRing(Quads q, Shape s) {
        int w = s.w(), h = s.h(), d = s.d();
        double yCurb0 = h + 0.002, yCurb1 = h + 0.08;
        double y0 = h + 0.08, y1 = h + 0.88;
        int minX = 1, maxX = w - 2, minZ = 1, maxZ = d - 2;

        // Straight N/S segments (bottom faces culled)
        double nsX0 = minX + 1, nsX1 = maxX;
        if (nsX1 > nsX0) {
            for (int z : new int[] {minZ, maxZ}) {
                for (int f = 0; f < 5; f++) {
                    q.side(f, nsX0, yCurb0, z + 0.04, nsX1, yCurb1, z + 0.96, Quads.DARK);
                    q.side(f, nsX0, y0, z + 0.08, nsX1, y1, z + 0.92, Quads.COIL_V);
                }
                for (int x = minX + 1; x < maxX; x++) {
                    if (x == w / 2 || ((x - minX) % 2 == 1 && Math.abs(x - w / 2) > 0)) {
                        for (int f = 0; f < 5; f++) {
                            q.side(f, x + 0.40, yCurb0, z + 0.01, x + 0.60, y1 + 0.07, z + 0.99, Quads.TRIM_H);
                        }
                        for (int f = 0; f < 5; f++) {
                            q.fitSide(f, x + 0.43, y1 + 0.07, z + 0.04, x + 0.57, y1 + 0.11, z + 0.96, Quads.PLATE_TRIM);
                        }
                    }
                }
            }
        }
        // Straight W/E segments (bottom faces culled)
        double weZ0 = minZ + 1, weZ1 = maxZ;
        if (weZ1 > weZ0) {
            for (int x : new int[] {minX, maxX}) {
                for (int f = 0; f < 5; f++) {
                    q.side(f, x + 0.04, yCurb0, weZ0, x + 0.96, yCurb1, weZ1, Quads.DARK);
                }
                for (int f = 0; f < 4; f++) {
                    q.side(f, x + 0.08, y0, weZ0, x + 0.92, y1, weZ1, Quads.COIL_V);
                }
                q.side(4, x + 0.08, y0, weZ0, x + 0.92, y1, weZ1, Quads.COIL_H);
                for (int z = minZ + 1; z < maxZ; z++) {
                    if (z == d / 2 || ((z - minZ) % 2 == 1 && Math.abs(z - d / 2) > 0)) {
                        for (int f = 0; f < 5; f++) {
                            q.side(f, x + 0.01, yCurb0, z + 0.40, x + 0.99, y1 + 0.07, z + 0.60, Quads.TRIM_H);
                        }
                        for (int f = 0; f < 5; f++) {
                            q.fitSide(f, x + 0.04, y1 + 0.07, z + 0.43, x + 0.96, y1 + 0.11, z + 0.57, Quads.PLATE_TRIM);
                        }
                    }
                }
            }
        }

        diagonalCorner(q, minX, minZ, y0, y1, -1, -1);
        diagonalCorner(q, maxX, minZ, y0, y1, +1, -1);
        diagonalCorner(q, minX, maxZ, y0, y1, -1, +1);
        diagonalCorner(q, maxX, maxZ, y0, y1, +1, +1);

        double midX = w * 0.5, midZ = d * 0.5;
        if (s.kind(w / 2, h - 1, 0) != BUS && s.kind(w / 2, h - 1, 0) != CONTROLLER) {
            slopedRoofPipe(q, midX, minZ + 0.08, h + 0.68, 0.35, h + 0.12, 0, -1);
        }
        if (s.kind(w / 2, h - 1, d - 1) != BUS && s.kind(w / 2, h - 1, d - 1) != CONTROLLER) {
            slopedRoofPipe(q, midX, maxZ + 0.92, h + 0.68, d - 0.35, h + 0.12, 0, +1);
        }
        if (s.kind(0, h - 1, d / 2) != BUS && s.kind(0, h - 1, d / 2) != CONTROLLER) {
            slopedRoofPipe(q, minX + 0.08, midZ, h + 0.68, 0.35, h + 0.12, -1, 0);
        }
        if (s.kind(w - 1, h - 1, d / 2) != BUS && s.kind(w - 1, h - 1, d / 2) != CONTROLLER) {
            slopedRoofPipe(q, maxX + 0.92, midZ, h + 0.68, w - 0.35, h + 0.12, +1, 0);
        }
    }

    private static void emitDeck(Quads q, Shape s, int yLayer, int face, double yCoord,
                                 int portTile, int consoleTile, boolean centerVent) {
        int w = s.w(), d = s.d();
        for (int z = 0; z < d; z++) {
            int runStart = -1;
            for (int x = 0; x < w; x++) {
                int k = s.kind(x, yLayer, z);
                int special = -1;
                if (k == BUS) {
                    special = portTile;
                } else if (k == CONTROLLER) {
                    special = consoleTile;
                } else if ((x == 0 || x == w - 1) && (z == 0 || z == d - 1)) {
                    special = Quads.PILLAR_END;
                } else if (centerVent && x == w / 2 && z == d / 2) {
                    special = Quads.VENT_SQ;
                }
                if (special >= 0) {
                    if (runStart >= 0) {
                        q.side(face, runStart, yCoord, z, x, yCoord, z + 1, Quads.TRIM_H);
                        runStart = -1;
                    }
                    q.fitSide(face, x, yCoord, z, x + 1, yCoord, z + 1, special);
                } else if (runStart < 0) {
                    runStart = x;
                }
            }
            if (runStart >= 0) {
                q.side(face, runStart, yCoord, z, w, yCoord, z + 1, Quads.TRIM_H);
            }
        }
    }

    private static void slopedRoofPipe(Quads q, double cx, double cIn, double yIn, double cOut, double yOut, int dx, int dz) {
        double r = 0.09;
        if (dz != 0) {
            double x0 = cx - r, x1 = cx + r;
            q.box(x0 - 0.06, yOut - 0.10, cOut - 0.12, x1 + 0.06, yOut + 0.06, cOut + 0.12, Quads.DARK);
            float ny = 0.80f, nz = dz * 0.60f;
            q.quad(x0, yIn + r, cIn, x1, yIn + r, cIn, x1, yOut + r, cOut, x0, yOut + r, cOut, 0f, ny, nz, 0.2, 0.9, Quads.COIL_H);
            q.quad(x0, yIn - r, cIn, x0, yIn + r, cIn, x0, yOut + r, cOut, x0, yOut - r, cOut, -1f, 0f, 0f, 0.9, 0.2, Quads.PIPE);
            q.quad(x1, yIn + r, cIn, x1, yIn - r, cIn, x1, yOut - r, cOut, x1, yOut + r, cOut, 1f, 0f, 0f, 0.9, 0.2, Quads.PIPE);
        } else {
            double xIn = cx, xOut = cOut, z0 = cIn - r, z1 = cIn + r;
            q.box(xOut - 0.12, yOut - 0.10, z0 - 0.06, xOut + 0.12, yOut + 0.06, z1 + 0.06, Quads.DARK);
            float ny = 0.80f, nx = dx * 0.60f;
            q.quad(xIn, yIn + r, z0, xIn, yIn + r, z1, xOut, yOut + r, z1, xOut, yOut + r, z0, nx, ny, 0f, 0.2, 0.9, Quads.COIL_V);
            q.quad(xIn, yIn - r, z0, xIn, yIn + r, z0, xOut, yOut + r, z0, xOut, yOut - r, z0, 0f, 0f, -1f, 0.9, 0.2, Quads.PIPE);
            q.quad(xIn, yIn + r, z1, xIn, yIn - r, z1, xOut, yOut - r, z1, xOut, yOut + r, z1, 0f, 0f, 1f, 0.9, 0.2, Quads.PIPE);
        }
    }

    private static void diagonalCorner(Quads q, int x, int z, double y0, double y1, int cxSign, int czSign) {
        double yBot = y0 - 0.078;
        double yTop = y1 + 0.07;
        double ox = cxSign < 0 ? x + 0.01 : x + 0.99;
        double oz = czSign < 0 ? z + 0.01 : z + 0.99;
        double ix = cxSign < 0 ? x + 1.0 : x;
        double iz = czSign < 0 ? z + 1.0 : z;
        double cxCut = ox - cxSign * 0.34;
        double czCut = oz - czSign * 0.34;

        float diagNx = (float) (cxSign * 0.70710678);
        float diagNz = (float) (czSign * 0.70710678);
        q.quad(cxCut, yBot, oz, ox, yBot, czCut, ox, yTop, czCut, cxCut, yTop, oz, diagNx, 0f, diagNz, 0.48, yTop - yBot, Quads.TRIM_H);
        q.quad(ox, yBot, czCut, ox, yBot, iz, ox, yTop, iz, ox, yTop, czCut, cxSign, 0f, 0f, Math.abs(iz - czCut), yTop - yBot, Quads.TRIM_H);
        q.quad(cxCut, yBot, oz, ix, yBot, oz, ix, yTop, oz, cxCut, yTop, oz, 0f, 0f, czSign, Math.abs(ix - cxCut), yTop - yBot, Quads.TRIM_H);
        q.quad(ix, yBot, oz, ix, yBot, iz, ix, yTop, iz, ix, yTop, oz, -cxSign, 0f, 0f, Math.abs(iz - oz), yTop - yBot, Quads.TRIM_H);
        q.quad(ox, yBot, iz, ix, yBot, iz, ix, yTop, iz, ox, yTop, iz, 0f, 0f, -czSign, Math.abs(ix - ox), yTop - yBot, Quads.TRIM_H);

        q.quad(cxCut, yTop, oz, ox, yTop, czCut, ix, yTop, czCut, ix, yTop, oz, 0f, 1f, 0f, Math.abs(ix - ox), Math.abs(czCut - oz), Quads.TRIM_H);
        q.quad(ox, yTop, czCut, ox, yTop, iz, ix, yTop, iz, ix, yTop, czCut, 0f, 1f, 0f, Math.abs(ix - ox), Math.abs(iz - czCut), Quads.TRIM_H);

        double mx0 = cxSign < 0 ? x + 0.36 : x + 0.14;
        double mx1 = cxSign < 0 ? x + 0.86 : x + 0.64;
        double mz0 = czSign < 0 ? z + 0.36 : z + 0.14;
        double mz1 = czSign < 0 ? z + 0.86 : z + 0.64;
        for (int f = 0; f < 5; f++) {
            q.fitSide(f, mx0, yTop, mz0, mx1, yTop + 0.04, mz1, Quads.BAND);
            q.fitSide(f, mx0 + 0.06, yTop + 0.04, mz0 + 0.06, mx1 - 0.06, yTop + 0.065, mz1 - 0.06, Quads.PLATE_TRIM);
        }
    }

    // ------------------------------------------------------------------
    // 5b. Capacitor Matrix roof: 2B Containment Spire / Vault Crown + 4 diagonal conduits
    // ------------------------------------------------------------------
    private static void capacitorRoof(Quads q, Shape s) {
        int w = s.w(), h = s.h(), d = s.d();
        double cx = w * 0.5, cz = d * 0.5;
        int save = q.light;
        int saveColor = q.color;
        int glowTile = s.running() ? (s.chargeLevel() >= 7 ? Quads.CYAN : Quads.VIOLET) : Quads.OFF;
        int glowColor = s.running() ? 0xFFFFFFFF : 0xFF566674;

        // Low stepped dark-steel crown perimeter rim (bottom faces culled)
        double rimW = 0.52;
        double yRim = h + 0.28, yLip = h + 0.34;
        for (int f = 0; f < 5; f++) {
            q.side(f, 1.0, h, 1.0, w - 1.0, yRim, 1.0 + rimW, Quads.DARK);
            q.side(f, 1.0, h, d - 1.0 - rimW, w - 1.0, yRim, d - 1.0, Quads.DARK);
            q.side(f, 1.0, h, 1.0 + rimW, 1.0 + rimW, yRim, d - 1.0 - rimW, Quads.DARK);
            q.side(f, w - 1.0 - rimW, h, 1.0 + rimW, w - 1.0, yRim, d - 1.0 - rimW, Quads.DARK);
            q.side(f, 0.96, yRim, 0.96, w - 0.96, yLip, 1.04 + rimW, Quads.TRIM_H);
            q.side(f, 0.96, yRim, d - 1.04 - rimW, w - 0.96, yLip, d - 0.96, Quads.TRIM_H);
            q.side(f, 0.96, yRim, 1.04 + rimW, 1.04 + rimW, yLip, d - 1.04 - rimW, Quads.TRIM_H);
            q.side(f, w - 1.04 - rimW, yRim, 1.04 + rimW, w - 0.96, yLip, d - 1.04 - rimW, Quads.TRIM_H);
        }

        // 4 corner insulator anchor pylons with glowing caps
        int[][] corners = {{1, 1}, {w - 2, 1}, {1, d - 2}, {w - 2, d - 2}};
        for (int[] c : corners) {
            if (s.kind(c[0], h - 1, c[1]) == BUS) {
                continue;
            }
            double px = c[0], pz = c[1];
            for (int f = 0; f < 5; f++) {
                q.fitSide(f, px + 0.12, h, pz + 0.12, px + 0.88, h + 0.56, pz + 0.88, Quads.PLATE_TRIM);
            }
            if (s.running()) {
                q.light = Quads.FULL_BRIGHT;
            }
            q.color = glowColor;
            for (int f = 0; f < 5; f++) {
                q.fitSide(f, px + 0.26, h + 0.56, pz + 0.26, px + 0.74, h + 0.68, pz + 0.74, glowTile);
            }
            q.light = save;
            q.color = saveColor;
        }

        // Central Containment Spire pedestal
        double r1 = w >= 7 ? 1.45 : 0.95;
        double r2 = w >= 7 ? 0.95 : 0.70;
        for (int f = 0; f < 5; f++) {
            q.side(f, cx - r1, h, cz - r1, cx + r1, h + 0.30, cz + r1, Quads.DARK);
            q.side(f, cx - r2, h + 0.30, cz - r2, cx + r2, h + 0.58, cz + r2, Quads.PLATE_TRIM);
        }

        // Central glowing violet crystal core + apex cap
        if (s.running()) {
            q.light = Quads.FULL_BRIGHT;
        }
        q.color = glowColor;
        for (int f = 0; f < 4; f++) {
            q.side(f, cx - 0.40, h + 0.58, cz - 0.40, cx + 0.40, h + 1.86, cz + 0.40, s.running() ? Quads.VIOLET : Quads.OFF);
        }
        for (int f = 0; f < 5; f++) {
            q.side(f, cx - 0.28, h + 1.86, cz - 0.28, cx + 0.28, h + 2.04, cz + 0.28, glowTile);
        }
        q.light = save;
        q.color = saveColor;

        // 4 corner titanium containment ribs around the crystal core
        for (double sx : new double[] {-0.48, 0.48}) {
            for (double sz : new double[] {-0.48, 0.48}) {
                for (int f = 0; f < 5; f++) {
                    q.side(f, cx + sx - 0.07, h + 0.58, cz + sz - 0.07, cx + sx + 0.07, h + 1.90, cz + sz + 0.07, Quads.TRIM_V);
                }
            }
        }
        // Upper floating titanium collar ring (4 bars around core)
        double ry0 = h + 1.66, ry1 = h + 1.82;
        double ro = 0.58, ri = 0.44;
        for (int f = 0; f < 6; f++) {
            q.side(f, cx - ro, ry0, cz - ro, cx + ro, ry1, cz - ri, Quads.BAND);
            q.side(f, cx - ro, ry0, cz + ri, cx + ro, ry1, cz + ro, Quads.BAND);
            q.side(f, cx - ro, ry0, cz - ri, cx - ri, ry1, cz + ri, Quads.BAND);
            q.side(f, cx + ri, ry0, cz - ri, cx + ro, ry1, cz + ri, Quads.BAND);
        }

        // 4 Diagonal Power Conduits connecting corner anchor pylons cleanly into the spire ribs
        for (int[] c : corners) {
            double sx = c[0] == 1 ? -1.0 : 1.0;
            double sz = c[1] == 1 ? -1.0 : 1.0;
            double x0 = c[0] + 0.5, y0 = h + 0.40, z0 = c[1] + 0.5;
            double x1 = cx + sx * 0.48, y1 = h + 1.15, z1 = cz + sz * 0.48;
            diagConduit(q, x0, y0, z0, x1, y1, z1, 0.11);
        }
    }

    private static void diagConduit(Quads q, double x0, double y0, double z0, double x1, double y1, double z1, double r) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4) {
            return;
        }
        double fx = dx / len, fy = dy / len, fz = dz / len;
        // right = normalize(cross((0, 1, 0), fwd)) = (fz, 0, -fx)
        double rLen = Math.sqrt(fz * fz + fx * fx);
        double rx = rLen > 1e-4 ? fz / rLen : 1.0;
        double rz = rLen > 1e-4 ? -fx / rLen : 0.0;
        // up = cross(fwd, right)
        double ux = fy * rz;
        double uy = fz * rx - fx * rz;
        double uz = -fy * rx;

        double ax = -rx * r - ux * r, ay = -uy * r, az = -rz * r - uz * r;
        double bx =  rx * r - ux * r, by = -uy * r, bz =  rz * r - uz * r;
        double cx =  rx * r + ux * r, cy =  uy * r, cz =  rz * r + uz * r;
        double ex = -rx * r + ux * r, ey =  uy * r, ez = -rz * r + uz * r;

        q.quad(x0 + ax, y0 + ay, z0 + az, x0 + bx, y0 + by, z0 + bz,
               x1 + bx, y1 + by, z1 + bz, x1 + ax, y1 + ay, z1 + az,
               (float) -ux, (float) -uy, (float) -uz, 1.0, 1.0, Quads.PIPE);
        q.quad(x0 + bx, y0 + by, z0 + bz, x0 + cx, y0 + cy, z0 + cz,
               x1 + cx, y1 + cy, z1 + cz, x1 + bx, y1 + by, z1 + bz,
               (float) rx, 0f, (float) rz, 1.0, 1.0, Quads.PIPE);
        q.quad(x0 + cx, y0 + cy, z0 + cz, x0 + ex, y0 + ey, z0 + ez,
               x1 + ex, y1 + ey, z1 + ez, x1 + cx, y1 + cy, z1 + cz,
               (float) ux, (float) uy, (float) uz, 1.0, 1.0, Quads.PIPE);
        q.quad(x0 + ex, y0 + ey, z0 + ez, x0 + ax, y0 + ay, z0 + az,
               x1 + ax, y1 + ay, z1 + az, x1 + ex, y1 + ey, z1 + ez,
               (float) -rx, 0f, (float) -rz, 1.0, 1.0, Quads.PIPE);
    }

    // ------------------------------------------------------------------
    // 6. Interior enclosure (opaque shell inner faces)
    // ------------------------------------------------------------------
    private static void interiorShell(Quads q, Shape s) {
        int w = s.w(), h = s.h(), d = s.d();
        if (w > 2 && d > 2) {
            q.side(4, GLASS_INSET, 1, GLASS_INSET, w - GLASS_INSET, 1, d - GLASS_INSET, Quads.DARK);
            q.side(5, GLASS_INSET, h - 1, GLASS_INSET, w - GLASS_INSET, h - 1, d - GLASS_INSET, Quads.DARK);
        }
        for (int y = 1; y < h - 1; y++) {
            int nRun = -1, sRun = -1;
            for (int x = 1; x <= w - 1; x++) {
                boolean nSolid = x < w - 1 && s.kind(x, y, 0) != GLASS;
                if (nSolid && nRun < 0) {
                    nRun = x;
                } else if (!nSolid && nRun >= 0) {
                    q.side(1, nRun, y, 1, x, y + 1, 1, Quads.DARK);
                    nRun = -1;
                }
                boolean sSolid = x < w - 1 && s.kind(x, y, d - 1) != GLASS;
                if (sSolid && sRun < 0) {
                    sRun = x;
                } else if (!sSolid && sRun >= 0) {
                    q.side(0, sRun, y, d - 1, x, y + 1, d - 1, Quads.DARK);
                    sRun = -1;
                }
            }
            int wRun = -1, eRun = -1;
            for (int z = 1; z <= d - 1; z++) {
                boolean wSolid = z < d - 1 && s.kind(0, y, z) != GLASS;
                if (wSolid && wRun < 0) {
                    wRun = z;
                } else if (!wSolid && wRun >= 0) {
                    q.side(3, 1, y, wRun, 1, y + 1, z, Quads.DARK);
                    wRun = -1;
                }
                boolean eSolid = z < d - 1 && s.kind(w - 1, y, z) != GLASS;
                if (eSolid && eRun < 0) {
                    eRun = z;
                } else if (!eSolid && eRun >= 0) {
                    q.side(2, w - 1, y, eRun, w - 1, y + 1, z, Quads.DARK);
                    eRun = -1;
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // 7. Streamlined interior copper coils & stabilizer nodes
    // ------------------------------------------------------------------
    private static boolean linked(int k) {
        return k == COIL || k == FRAME;
    }

    private static void inside(Quads q, Shape s) {
        int light = q.light;
        int color = q.color;
        int core = s.capacitor() ? Quads.VIOLET : Quads.CYAN;
        int strut = s.capacitor() ? Quads.AMBER : Quads.VIOLET;
        int lit = s.running() ? 0xFFFFFFFF : 0xFF566674;
        for (int y = 1; y < s.h() - 1; y++) {
            for (int z = 1; z < s.d() - 1; z++) {
                for (int x = 1; x < s.w() - 1; x++) {
                    int k = s.kind(x, y, z);
                    if (!linked(k)) {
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

    private static void capacitorInside(Quads q, Shape s) {
        int light = q.light;
        int color = q.color;
        int lit = s.running() ? 0xFFFFFFFF : 0xFF566674;
        for (int y = 1; y < s.h() - 1; y++) {
            for (int z = 1; z < s.d() - 1; z++) {
                for (int x = 1; x < s.w() - 1; x++) {
                    int k = s.kind(x, y, z);
                    if (!linked(k)) {
                        continue;
                    }
                    if (k == COIL) {
                        boolean below = s.kind(x, y - 1, z) == COIL;
                        if (!below) {
                            int yTop = y + 1;
                            while (yTop < s.h() - 1 && s.kind(x, yTop, z) == COIL) {
                                yTop++;
                            }
                            q.box(x + 0.16, y, z + 0.16, x + 0.84, y + 0.12, z + 0.84, Quads.TRIM_H);
                            q.box(x + 0.16, yTop - 0.12, z + 0.16, x + 0.84, yTop, z + 0.84, Quads.TRIM_H);
                            int save = q.light;
                            q.light = Quads.FULL_BRIGHT;
                            q.color = lit;
                            for (int f = 0; f < 4; f++) {
                                q.side(f, x + 0.30, y + 0.12, z + 0.30, x + 0.70, yTop - 0.12, z + 0.70, Quads.VIOLET);
                            }
                            q.light = save;
                            q.color = 0xFFFFFFFF;
                        }
                        // Sleek solid titanium containment rings
                        for (int f = 0; f < 6; f++) {
                            q.side(f, x + 0.22, y + 0.24, z + 0.22, x + 0.78, y + 0.34, z + 0.78, Quads.BAND);
                            q.side(f, x + 0.22, y + 0.66, z + 0.22, x + 0.78, y + 0.76, z + 0.78, Quads.BAND);
                        }
                        arms(q, s, x, y, z, 0.78, Quads.TRIM_H);
                    } else {
                        node(q, s, x, y, z, Quads.CYAN, lit);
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
        if (!below) {
            q.box(x + 0.14, y, z + 0.14, x + 0.86, y + 0.10, z + 0.86, Quads.TRIM_H);
        }
        if (!above) {
            q.box(x + 0.14, y + 0.90, z + 0.14, x + 0.86, y + 1.0, z + 0.86, Quads.TRIM_H);
        }
        q.box(x + 0.20, y + 0.14, z + 0.20, x + 0.80, y + 0.86, z + 0.80, Quads.COIL_H);
        if (!below) {
            int yTop = y + 1;
            while (yTop < s.h() - 1 && s.kind(x, yTop, z) == COIL) {
                yTop++;
            }
            int save = q.light;
            q.light = Quads.FULL_BRIGHT;
            q.color = lit;
            for (int f = 0; f < 4; f++) {
                q.side(f, x + 0.38, y, z + 0.38, x + 0.62, yTop, z + 0.62, core);
            }
            q.side(4, x + 0.38, y, z + 0.38, x + 0.62, yTop, z + 0.62, core);
            q.side(5, x + 0.38, y, z + 0.38, x + 0.62, yTop, z + 0.62, core);
            q.light = save;
            q.color = 0xFFFFFFFF;
        }
        arms(q, s, x, y, z, 0.80, Quads.TRIM_H);
    }

    private static void node(Quads q, Shape s, int x, int y, int z, int strut, int lit) {
        int save = q.light;
        q.light = Quads.FULL_BRIGHT;
        q.color = lit;
        q.box(x + 0.34, y + 0.34, z + 0.34, x + 0.66, y + 0.66, z + 0.66, strut);
        if (linked(s.kind(x, y + 1, z))) {
            for (int f = 0; f < 4; f++) {
                q.side(f, x + 0.43, y + 0.66, z + 0.43, x + 0.57, y + 1.34, z + 0.57, strut);
            }
        }
        arms(q, s, x, y, z, 0.66, strut);
        q.light = save;
        q.color = 0xFFFFFFFF;
    }

    private static void arms(Quads q, Shape s, int x, int y, int z, double from, int tile) {
        int kE = s.kind(x + 1, y, z);
        if (linked(kE)) {
            double to = kE == COIL ? 1.20 : 1.34;
            q.side(0, x + from, y + 0.43, z + 0.43, x + to, y + 0.57, z + 0.57, tile);
            q.side(1, x + from, y + 0.43, z + 0.43, x + to, y + 0.57, z + 0.57, tile);
            q.side(4, x + from, y + 0.43, z + 0.43, x + to, y + 0.57, z + 0.57, tile);
            q.side(5, x + from, y + 0.43, z + 0.43, x + to, y + 0.57, z + 0.57, tile);
        }
        int kS = s.kind(x, y, z + 1);
        if (linked(kS)) {
            double to = kS == COIL ? 1.20 : 1.34;
            q.side(2, x + 0.43, y + 0.43, z + from, x + 0.57, y + 0.57, z + to, tile);
            q.side(3, x + 0.43, y + 0.43, z + from, x + 0.57, y + 0.57, z + to, tile);
            q.side(4, x + 0.43, y + 0.43, z + from, x + 0.57, y + 0.57, z + to, tile);
            q.side(5, x + 0.43, y + 0.43, z + from, x + 0.57, y + 0.57, z + to, tile);
        }
    }
}
