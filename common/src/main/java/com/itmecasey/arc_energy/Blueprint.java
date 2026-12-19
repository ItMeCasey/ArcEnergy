package com.itmecasey.arc_energy;

import java.util.ArrayList;
import java.util.List;

/** Pure-Java blueprint generator and layer-by-layer evaluator for Reactor, Capacitor, and Substation multiblocks. */
public final class Blueprint {
    public static final byte OTHER = -1;
    public static final byte AIR = 0;
    public static final byte CASING = 1;
    public static final byte GLASS = 2;
    public static final byte COIL = 3;
    public static final byte FRAME = 4;
    public static final byte BUS = 5;
    public static final byte CONTROLLER = 6;

    /** Facing of the controller block's front face (pointing toward the player). */
    public static final int NORTH = 0;
    public static final int SOUTH = 1;
    public static final int WEST = 2;
    public static final int EAST = 3;

    private Blueprint() {
    }

    /** World-aligned target layout. {@code kinds} uses {@code x + z * w + y * w * d}, matching ControllerBlockEntity. */
    public record Plan(int minX, int minY, int minZ, int w, int h, int d, byte[] kinds, int[] counts) {
        public int index(int x, int y, int z) {
            return x + z * w + y * w * d;
        }

        public byte kindAt(int x, int y, int z) {
            return kinds[index(x, y, z)];
        }

        public boolean contains(int wx, int wy, int wz, int pad) {
            return wx >= minX - pad && wx < minX + w + pad
                    && wy >= minY - pad && wy < minY + h + pad
                    && wz >= minZ - pad && wz < minZ + d + pad;
        }
    }

    /** One ghost block or wrong-block highlight relative to {@code plan.minX/Y/Z}. */
    public record GhostCell(int x, int y, int z, byte expected, boolean wrong) {
    }

    /** Live comparison between a {@link Plan} and the blocks currently in the world. */
    public record Evaluation(int activeLayer, int totalLayers, int missingInView, int wrongInView,
                             int totalMissing, int totalWrong, int[] remainingByKind, List<GhostCell> ghosts) {
    }

    /** Clamps dimensions to valid multiblock sizes (and snaps Reactor/Capacitor width & depth to odd values). */
    public static int[] clampSize(Kind kind, int w, int h, int d, int minSize, int maxW, int maxH, int maxD) {
        if (kind == Kind.SUBSTATION) {
            return new int[] {
                    Math.clamp(w, Rules.SUBSTATION_MIN, Rules.SUBSTATION_MAX),
                    Math.clamp(h, Rules.SUBSTATION_MIN, Rules.SUBSTATION_MAX),
                    Math.clamp(d, Rules.SUBSTATION_MIN, Rules.SUBSTATION_MAX)
            };
        }
        int minOdd = (minSize & 1) == 0 ? minSize + 1 : minSize;
        int cw = snapOdd(Math.clamp(w, minOdd, maxW), minOdd, maxW);
        int ch = Math.clamp(h, minSize, maxH);
        int cd = snapOdd(Math.clamp(d, minOdd, maxD), minOdd, maxD);
        return new int[] {cw, ch, cd};
    }

    private static int snapOdd(int val, int min, int max) {
        if ((val & 1) == 1) {
            return val;
        }
        if (val + 1 <= max) {
            return val + 1;
        }
        return Math.max(min, val - 1);
    }

    /** Generates a recommended showcase blueprint anchored at the controller position and facing. */
    public static Plan generate(Kind kind, int ctrlX, int ctrlY, int ctrlZ, int facing,
                                int frontW, int h, int depthD, int yOffset) {
        int backX = switch (facing) {
            case NORTH -> 0;
            case SOUTH -> 0;
            case WEST -> 1;
            default -> -1;
        };
        int backZ = switch (facing) {
            case NORTH -> 1;
            case SOUTH -> -1;
            default -> 0;
        };
        // Facing counter-clockwise: player's right when looking at the controller front face.
        int rightX = switch (facing) {
            case NORTH -> -1;
            case SOUTH -> 1;
            default -> 0;
        };
        int rightZ = switch (facing) {
            case WEST -> 1;
            case EAST -> -1;
            default -> 0;
        };

        int ctrlLx = (frontW - 1) / 2;
        int ctrlLy = kind == Kind.SUBSTATION ? 0 : Math.clamp(yOffset, 0, Math.min(1, h - 1));
        int ctrlLz = 0;

        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int lx : new int[] {0, frontW - 1}) {
            for (int lz : new int[] {0, depthD - 1}) {
                int wx = ctrlX + (lx - ctrlLx) * rightX + (lz - ctrlLz) * backX;
                int wz = ctrlZ + (lx - ctrlLx) * rightZ + (lz - ctrlLz) * backZ;
                minX = Math.min(minX, wx);
                maxX = Math.max(maxX, wx);
                minZ = Math.min(minZ, wz);
                maxZ = Math.max(maxZ, wz);
            }
        }
        minY = ctrlY - ctrlLy;
        maxY = minY + h - 1;

        int w = maxX - minX + 1;
        int d = maxZ - minZ + 1;
        byte[] kinds = new byte[w * h * d];
        int cx = frontW / 2;
        int cz = depthD / 2;

        for (int ly = 0; ly < h; ly++) {
            for (int lz = 0; lz < depthD; lz++) {
                for (int lx = 0; lx < frontW; lx++) {
                    byte k = recommendedKind(kind, frontW, h, depthD, ctrlLx, ctrlLy, cx, cz, lx, ly, lz);
                    int wx = ctrlX + (lx - ctrlLx) * rightX + (lz - ctrlLz) * backX;
                    int wy = ctrlY + (ly - ctrlLy);
                    int wz = ctrlZ + (lx - ctrlLx) * rightZ + (lz - ctrlLz) * backZ;
                    int rx = wx - minX;
                    int ry = wy - minY;
                    int rz = wz - minZ;
                    kinds[rx + rz * w + ry * w * d] = k;
                }
            }
        }
        return new Plan(minX, minY, minZ, w, h, d, kinds, countKinds(kinds));
    }

    private static byte recommendedKind(Kind kind, int frontW, int h, int depthD,
                                        int ctrlLx, int ctrlLy, int cx, int cz,
                                        int lx, int ly, int lz) {
        boolean shell = lx == 0 || ly == 0 || lz == 0 || lx == frontW - 1 || ly == h - 1 || lz == depthD - 1;
        if (kind == Kind.SUBSTATION) {
            if (!shell) {
                return COIL;
            }
            if (lx == ctrlLx && ly == 0 && lz == 0) {
                return CONTROLLER;
            }
            if (ly == 0 && lz == 0) {
                if (frontW == 2 && lx == 1) {
                    return BUS;
                }
                if (frontW > 2 && (lx == 0 || lx == frontW - 1)) {
                    return BUS;
                }
            }
            if (h >= 3 && ly >= 1 && ly <= h - 2) {
                boolean wallX = lx == 0 || lx == frontW - 1;
                boolean wallZ = lz == 0 || lz == depthD - 1;
                if ((wallZ && lx >= 1 && lx <= frontW - 2) || (wallX && lz >= 1 && lz <= depthD - 2)) {
                    return GLASS;
                }
            }
            return CASING;
        }

        // Reactor & Capacitor
        if (shell) {
            if (lx == ctrlLx && ly == ctrlLy && lz == 0) {
                return CONTROLLER;
            }
            if (ly == ctrlLy && lz == 0 && (lx == 1 || lx == frontW - 2)) {
                return BUS;
            }
            boolean wallX = lx == 0 || lx == frontW - 1;
            boolean wallZ = lz == 0 || lz == depthD - 1;
            boolean window = ly >= 2 && ly <= h - 3
                    && ((wallZ && lx >= 2 && lx <= frontW - 3) || (wallX && lz >= 2 && lz <= depthD - 3))
                    && !(wallX && wallZ);
            return window ? GLASS : CASING;
        }

        // Interior
        if (lx == cx && lz == cz) {
            return COIL;
        }
        if (frontW >= 7 && depthD >= 7) {
            if (Math.abs(lx - cx) <= 1 && Math.abs(lz - cz) <= 1) {
                if (kind == Kind.REACTOR) {
                    return ((lx + lz + ly) & 1) == 0 ? FRAME : COIL;
                }
                return Math.abs(lx - cx) + Math.abs(lz - cz) == 1 ? COIL : AIR;
            }
            return AIR;
        }
        // Starter 5x5x5 Reactor: 4 cardinal cooling frames around the central coil column at y = 1.
        if (kind == Kind.REACTOR && ly == 1 && Math.abs(lx - cx) + Math.abs(lz - cz) == 1) {
            return FRAME;
        }
        return AIR;
    }

    /** Wraps an exact last-formed multiblock snapshot for Repair Mode. */
    public static Plan fromSnapshot(int minX, int minY, int minZ, int w, int h, int d, byte[] kinds) {
        byte[] copy = kinds.clone();
        return new Plan(minX, minY, minZ, w, h, d, copy, countKinds(copy));
    }

    private static int[] countKinds(byte[] kinds) {
        int[] counts = new int[7];
        for (byte k : kinds) {
            if (k >= 1 && k <= 6) {
                counts[k]++;
            }
        }
        return counts;
    }

    private static boolean isShellPart(byte k) {
        return k == CASING || k == GLASS || k == BUS || k == CONTROLLER;
    }

    /**
     * Compares the live world block kinds ({@code actual}) against {@code plan}.
     * In blueprint mode, valid substitutions are accepted so the active layer still advances cleanly.
     * In repair mode, every block is compared strictly against the last-formed snapshot across all layers.
     */
    public static Evaluation evaluate(Plan plan, byte[] actual, boolean repairMode, boolean showAllLayers) {
        int w = plan.w(), h = plan.h(), d = plan.d();
        int total = w * h * d;
        boolean hasAnyCoil = false;
        int highestNonCtrlLayer = -1;
        for (int i = 0; i < total; i++) {
            byte a = actual[i];
            if (a == COIL) {
                hasAnyCoil = true;
            }
            if (a >= 1 && a <= 5) {
                int y = i / (w * d);
                if (y > highestNonCtrlLayer) {
                    highestNonCtrlLayer = y;
                }
            }
        }

        // State per cell: 0 = ok, 1 = missing, 2 = wrong
        byte[] state = new byte[total];
        int[] remainingByKind = new int[7];
        boolean[] layerBlocking = new boolean[h];
        int totalMissing = 0;
        int totalWrong = 0;

        for (int y = 0; y < h; y++) {
            for (int z = 0; z < d; z++) {
                for (int x = 0; x < w; x++) {
                    int idx = x + z * w + y * w * d;
                    byte exp = plan.kinds[idx];
                    byte act = actual[idx];
                    if (repairMode) {
                        if (act == exp) {
                            continue;
                        }
                        if (exp != AIR && act == AIR) {
                            state[idx] = 1;
                            totalMissing++;
                            remainingByKind[exp]++;
                            layerBlocking[y] = true;
                        } else {
                            state[idx] = 2;
                            totalWrong++;
                            if (exp >= 1 && exp <= 6) {
                                remainingByKind[exp]++;
                            }
                            layerBlocking[y] = true;
                        }
                        continue;
                    }

                    // Blueprint mode (accepts valid swaps)
                    if (exp == AIR) {
                        if (act != AIR && act != COIL && act != FRAME) {
                            state[idx] = 2;
                            totalWrong++;
                            layerBlocking[y] = true;
                        }
                    } else if (exp == CONTROLLER) {
                        if (act == CONTROLLER) {
                            // ok
                        } else if (act == AIR) {
                            state[idx] = 1;
                            totalMissing++;
                            remainingByKind[CONTROLLER]++;
                            layerBlocking[y] = true;
                        } else {
                            state[idx] = 2;
                            totalWrong++;
                            remainingByKind[CONTROLLER]++;
                            layerBlocking[y] = true;
                        }
                    } else if (exp == CASING || exp == GLASS) {
                        if (isShellPart(act)) {
                            // ok
                        } else if (act == AIR) {
                            state[idx] = 1;
                            totalMissing++;
                            remainingByKind[exp]++;
                            layerBlocking[y] = true;
                        } else {
                            state[idx] = 2;
                            totalWrong++;
                            remainingByKind[exp]++;
                            layerBlocking[y] = true;
                        }
                    } else if (exp == BUS) {
                        if (act == BUS || act == CASING || act == GLASS) {
                            // accepted without false-red (status still reports "No matrix bus" if none exist)
                        } else if (act == AIR) {
                            state[idx] = 1;
                            totalMissing++;
                            remainingByKind[BUS]++;
                            layerBlocking[y] = true;
                        } else {
                            state[idx] = 2;
                            totalWrong++;
                            remainingByKind[BUS]++;
                            layerBlocking[y] = true;
                        }
                    } else if (exp == COIL || exp == FRAME) {
                        if (act == COIL || act == FRAME) {
                            // ok
                        } else if (act == AIR) {
                            state[idx] = 1;
                            totalMissing++;
                            remainingByKind[exp]++;
                            // Allow advancing past optional interior cells once at least one coil exists and a higher layer is started.
                            if (!(hasAnyCoil && highestNonCtrlLayer > y)) {
                                layerBlocking[y] = true;
                            }
                        } else {
                            state[idx] = 2;
                            totalWrong++;
                            remainingByKind[exp]++;
                            layerBlocking[y] = true;
                        }
                    }
                }
            }
        }

        int activeLayer = -1;
        if (!repairMode && !showAllLayers) {
            for (int y = 0; y < h; y++) {
                if (layerBlocking[y]) {
                    activeLayer = y;
                    break;
                }
            }
        }

        List<GhostCell> ghosts = new ArrayList<>();
        int missingInView = 0;
        int wrongInView = 0;
        int yStart = activeLayer >= 0 ? activeLayer : 0;
        int yEnd = activeLayer >= 0 ? activeLayer : h - 1;
        if (repairMode || showAllLayers || activeLayer >= 0) {
            for (int y = yStart; y <= yEnd; y++) {
                for (int z = 0; z < d; z++) {
                    for (int x = 0; x < w; x++) {
                        int idx = x + z * w + y * w * d;
                        byte st = state[idx];
                        if (st == 1) {
                            ghosts.add(new GhostCell(x, y, z, plan.kinds[idx], false));
                            missingInView++;
                        } else if (st == 2) {
                            ghosts.add(new GhostCell(x, y, z, plan.kinds[idx], true));
                            wrongInView++;
                        }
                    }
                }
            }
        }
        return new Evaluation(activeLayer, h, missingInView, wrongInView, totalMissing, totalWrong, remainingByKind, ghosts);
    }
}
