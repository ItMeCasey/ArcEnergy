package com.itmecasey.arc_energy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Textured boxes and oriented quads out of the 64x128 structure atlas (4x8 tiles of 16x16).
 * Supports both direct streaming into a {@link VertexConsumer} (used by PylonRenderer fallback) and
 * off-frame baking into a flat-array {@link BakedMesh} (used by StructureRenderer / chunk sections).
 */
public final class Quads {
    // Row 0
    static final int PLATE = 0, PLATE_TRIM = 1, DARK = 2, TRIM = 3;
    // Row 1
    static final int PLINTH_SIDE = 4, VENT_SQ = 5, TRUSS = 6, BAND = 7;
    // Row 2
    static final int PILLAR_FACE = 8, PILLAR_END = 9, COIL_H = 10, COIL_V = 11;
    // Row 3
    static final int PIPE = 12, GLASS = 13, FRAME_AMBER = 14, FRAME_CYAN = 15;
    // Row 4
    static final int CONSOLE_REACTOR = 16, CONSOLE_CAPACITOR = 17, PORT_REACTOR = 18, PORT_CAPACITOR = 19;
    // Row 5
    static final int CYAN = 20, VIOLET = 21, AMBER = 22, OFF = 23;
    // Row 6
    static final int VENT_SLATS = 24, UPPER_TRUSS_SIDE = 25, TRIM_H = 26, STEEL = 27;
    // Row 7
    static final int PAD_CYAN = 28, PAD_VIOLET = 29, TRIM_V = 30, PILLAR_MID = 31;

    static final int FULL_BRIGHT = 15728880;

    private static final float TILE_U = 0.25F;
    private static final float TILE_V = 0.125F;
    private static final float PAD = 0.0005F;

    private static final float[][] NORMAL = {
        {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}
    };
    private static final float[][] NEG_NORMAL = {
        {0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, -1, 0}, {0, 1, 0}
    };
    private static final double[][] UA = {
        {-1, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {1, 0, 0}
    };
    private static final double[][] UB = {
        {0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}
    };

    /** Pre-baked, zero-allocation flat-array mesh for a formed multiblock or pylon pass. */
    public static final class BakedMesh {
        final float[] xyz;
        final float[] uv;
        final float[] nrm;
        final int[] argb;
        final boolean[] fullBright;
        public final int quads;

        BakedMesh(float[] xyz, float[] uv, float[] nrm, int[] argb, boolean[] fullBright, int quads) {
            this.xyz = xyz;
            this.uv = uv;
            this.nrm = nrm;
            this.argb = argb;
            this.fullBright = fullBright;
            this.quads = quads;
        }

        void emit(PoseStack.Pose pose, VertexConsumer out, int baseLight) {
            Matrix4f m = pose.pose();
            float m00 = m.m00(), m01 = m.m01(), m02 = m.m02();
            float m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
            float m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
            float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
            Matrix3f nm = pose.normal();
            float n00 = nm.m00(), n01 = nm.m01(), n02 = nm.m02();
            float n10 = nm.m10(), n11 = nm.m11(), n12 = nm.m12();
            float n20 = nm.m20(), n21 = nm.m21(), n22 = nm.m22();

            int p = 0;
            int t = 0;
            int n = 0;
            for (int i = 0; i < quads; i++) {
                int c = argb[i];
                int l = fullBright[i] ? FULL_BRIGHT : baseLight;
                float nx = nrm[n++], ny = nrm[n++], nz = nrm[n++];
                float tnx = n00 * nx + n10 * ny + n20 * nz;
                float tny = n01 * nx + n11 * ny + n21 * nz;
                float tnz = n02 * nx + n12 * ny + n22 * nz;
                for (int v = 0; v < 4; v++) {
                    float x = xyz[p++], y = xyz[p++], z = xyz[p++];
                    float tx = m00 * x + m10 * y + m20 * z + m30;
                    float ty = m01 * x + m11 * y + m21 * z + m31;
                    float tz = m02 * x + m12 * y + m22 * z + m32;
                    out.vertex(tx, ty, tz)
                            .color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, (c >>> 24) & 0xFF)
                            .uv(uv[t++], uv[t++])
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(l)
                            .normal(tnx, tny, tnz)
                            .endVertex();
                }
            }
        }

        /**
         * Emits quads into a chunk-section {@link VertexConsumer} ({@code DefaultVertexFormat.BLOCK}:
         * Position, Color, UV0, UV2). Bakes directional {@link CardinalLighting} shade into vertex
         * color and samples block/sky light from {@code region}.
         */
        public void emitSection(
                VertexConsumer out,
                BlockAndTintGetter region,
                int originX, int originY, int originZ,
                int secX, int secY, int secZ,
                double clampMaxX, double clampMaxY, double clampMaxZ,
                float u0, float v0, float uSpan, float vSpan,
                boolean filterToSection) {
            float cUp = 1.0f;
            float cDown = 0.5f;
            float cNorth = 0.8f;
            float cSouth = 0.8f;
            float cWest = 0.6f;
            float cEast = 0.6f;
            float offX = originX - secX;
            float offY = originY - secY;
            float offZ = originZ - secZ;
            int targetSecX = secX >> 4;
            int targetSecY = secY >> 4;
            int targetSecZ = secZ >> 4;
            BlockPos.MutableBlockPos samplePos = new BlockPos.MutableBlockPos();

            int p = 0;
            int t = 0;
            int n = 0;
            for (int i = 0; i < quads; i++) {
                float cx = (xyz[p] + xyz[p + 3] + xyz[p + 6] + xyz[p + 9]) * 0.25F;
                float cy = (xyz[p + 1] + xyz[p + 4] + xyz[p + 7] + xyz[p + 10]) * 0.25F;
                float cz = (xyz[p + 2] + xyz[p + 5] + xyz[p + 8] + xyz[p + 11]) * 0.25F;
                if (filterToSection) {
                    double clampedCx = com.itmecasey.arc_energy.Java17.clamp(cx, 0.001, Math.max(0.001, clampMaxX - 0.001));
                    double clampedCy = com.itmecasey.arc_energy.Java17.clamp(cy, 0.001, Math.max(0.001, clampMaxY - 0.001));
                    double clampedCz = com.itmecasey.arc_energy.Java17.clamp(cz, 0.001, Math.max(0.001, clampMaxZ - 0.001));
                    int qsx = SectionPos.blockToSectionCoord((int) Math.floor(originX + clampedCx));
                    int qsy = SectionPos.blockToSectionCoord((int) Math.floor(originY + clampedCy));
                    int qsz = SectionPos.blockToSectionCoord((int) Math.floor(originZ + clampedCz));
                    if (qsx != targetSecX || qsy != targetSecY || qsz != targetSecZ) {
                        p += 12;
                        t += 8;
                        n += 3;
                        continue;
                    }
                }
                float nx = nrm[n++];
                float ny = nrm[n++];
                float nz = nrm[n++];
                boolean fb = fullBright[i];
                int l;
                int shaded;
                int c = argb[i];
                if (fb) {
                    l = FULL_BRIGHT;
                    shaded = c;
                } else {
                    samplePos.set(
                            (int) Math.floor(originX + cx + nx * 0.55F),
                            (int) Math.floor(originY + cy + ny * 0.55F),
                            (int) Math.floor(originZ + cz + nz * 0.55F));
                    l = LightTexture.pack(region.getBrightness(LightLayer.BLOCK, samplePos), region.getBrightness(LightLayer.SKY, samplePos));
                    if (l == 0) {
                        samplePos.set(
                                (int) Math.floor(originX + cx),
                                (int) Math.floor(originY + cy),
                                (int) Math.floor(originZ + cz));
                        l = LightTexture.pack(region.getBrightness(LightLayer.BLOCK, samplePos), region.getBrightness(LightLayer.SKY, samplePos));
                    }
                    float shade = nx * nx * (nx > 0 ? cEast : cWest)
                            + ny * ny * (ny > 0 ? cUp : cDown)
                            + nz * nz * (nz > 0 ? cSouth : cNorth);
                    int a = (c >>> 24) & 0xFF;
                    int r = Math.min(255, Math.max(0, Math.round(((c >>> 16) & 0xFF) * shade)));
                    int g = Math.min(255, Math.max(0, Math.round(((c >>> 8) & 0xFF) * shade)));
                    int b = Math.min(255, Math.max(0, Math.round((c & 0xFF) * shade)));
                    shaded = (a << 24) | (r << 16) | (g << 8) | b;
                }
                for (int v = 0; v < 4; v++) {
                    float vx = xyz[p++] + offX;
                    float vy = xyz[p++] + offY;
                    float vz = xyz[p++] + offZ;
                    float su = u0 + uv[t++] * uSpan;
                    float sv = v0 + uv[t++] * vSpan;
                    out.vertex(vx, vy, vz)
                            .color((shaded >> 16) & 0xFF, (shaded >> 8) & 0xFF, shaded & 0xFF, (shaded >>> 24) & 0xFF)
                            .uv(su, sv)
                            .uv2(l)
                            .endVertex();
                }
            }
        }
    }

    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final boolean recording;
    int light;
    int color = 0xFFFFFFFF;
    /** Which pass this is: the clear glass goes in its own translucent pass. */
    boolean glassPass;
    /** Draws the faces turned the other way, to show the inside of a wall. */
    boolean flip;

    // Recording buffers (only allocated in recording mode)
    private float[] rXyz;
    private float[] rUv;
    private float[] rNrm;
    private int[] rArgb;
    private boolean[] rFb;
    private int rQuads;

    Quads(PoseStack.Pose pose, VertexConsumer out, int light) {
        this.pose = pose;
        this.out = out;
        this.recording = false;
        this.light = light;
    }

    Quads(boolean glassPass) {
        this.pose = null;
        this.out = null;
        this.recording = true;
        this.glassPass = glassPass;
        int cap = glassPass ? 64 : 1024;
        this.rXyz = new float[cap * 12];
        this.rUv = new float[cap * 8];
        this.rNrm = new float[cap * 3];
        this.rArgb = new int[cap];
        this.rFb = new boolean[cap];
    }

    BakedMesh finish() {
        return new BakedMesh(
                Arrays.copyOf(rXyz, rQuads * 12),
                Arrays.copyOf(rUv, rQuads * 8),
                Arrays.copyOf(rNrm, rQuads * 3),
                Arrays.copyOf(rArgb, rQuads),
                Arrays.copyOf(rFb, rQuads),
                rQuads);
    }

    private static boolean isUniform(int tile) {
        return tile == DARK || tile == TRIM_H || tile == TRIM_V
                || tile == FRAME_AMBER || tile == FRAME_CYAN
                || tile == CYAN || tile == VIOLET || tile == AMBER || tile == OFF;
    }

    /** All six faces of a box, tiled 1:1 per block. */
    void box(double x0, double y0, double z0, double x1, double y1, double z1, int tile) {
        for (int face = 0; face < 6; face++) {
            side(face, x0, y0, z0, x1, y1, z1, tile);
        }
    }

    /** All six faces of a box, each mapped to the full tile (0..1 UV) so frames/rivets never clip. */
    void fitBox(double x0, double y0, double z0, double x1, double y1, double z1, int tile) {
        for (int face = 0; face < 6; face++) {
            fitSide(face, x0, y0, z0, x1, y1, z1, tile);
        }
    }

    /** One face of a box, mapped to the full tile (0..1 UV) with no subdivision. */
    void fitSide(int face, double x0, double y0, double z0, double x1, double y1, double z1, int tile) {
        if ((tile == GLASS) != glassPass) {
            return;
        }
        double ox, oy, oz, la, lb;
        switch (face) {
            case 0 -> { ox = x1; oy = y0; oz = z0; la = x1 - x0; lb = y1 - y0; }
            case 1 -> { ox = x0; oy = y0; oz = z1; la = x1 - x0; lb = y1 - y0; }
            case 2 -> { ox = x0; oy = y0; oz = z0; la = z1 - z0; lb = y1 - y0; }
            case 3 -> { ox = x1; oy = y0; oz = z1; la = z1 - z0; lb = y1 - y0; }
            case 4 -> { ox = x0; oy = y1; oz = z1; la = x1 - x0; lb = z1 - z0; }
            default -> { ox = x0; oy = y0; oz = z0; la = x1 - x0; lb = z1 - z0; }
        }
        if (la <= 1e-6 || lb <= 1e-6) {
            return;
        }
        double[] ua = UA[face];
        double[] ub = UB[face];
        float[] n = flip ? NEG_NORMAL[face] : NORMAL[face];
        float u0 = (tile % 4) * TILE_U;
        float v0 = (tile / 4) * TILE_V;
        float us = u0 + PAD;
        float ue = u0 + TILE_U - PAD;
        float vs = v0 + PAD;
        float ve = v0 + TILE_V - PAD;
        emitFaceQuad(ox, oy, oz, ua, ub, 0, 0, la, lb, us, vs, ue, ve, n[0], n[1], n[2]);
    }

    /** One face of a box, by index: 0 north, 1 south, 2 west, 3 east, 4 up, 5 down. */
    void side(int face, double x0, double y0, double z0, double x1, double y1, double z1, int tile) {
        if ((tile == GLASS) != glassPass) {
            return;
        }
        double ox, oy, oz, la, lb;
        switch (face) {
            case 0 -> { ox = x1; oy = y0; oz = z0; la = x1 - x0; lb = y1 - y0; }
            case 1 -> { ox = x0; oy = y0; oz = z1; la = x1 - x0; lb = y1 - y0; }
            case 2 -> { ox = x0; oy = y0; oz = z0; la = z1 - z0; lb = y1 - y0; }
            case 3 -> { ox = x1; oy = y0; oz = z1; la = z1 - z0; lb = y1 - y0; }
            case 4 -> { ox = x0; oy = y1; oz = z1; la = x1 - x0; lb = z1 - z0; }
            default -> { ox = x0; oy = y0; oz = z0; la = x1 - x0; lb = z1 - z0; }
        }
        if (la <= 1e-6 || lb <= 1e-6) {
            return;
        }
        double[] ua = UA[face];
        double[] ub = UB[face];
        float[] n = flip ? NEG_NORMAL[face] : NORMAL[face];
        float u0 = (tile % 4) * TILE_U;
        float v0 = (tile / 4) * TILE_V;

        if (isUniform(tile)) {
            float us = u0 + PAD;
            float ue = u0 + TILE_U - PAD;
            float vs = v0 + PAD;
            float ve = v0 + TILE_V - PAD;
            emitFaceQuad(ox, oy, oz, ua, ub, 0, 0, la, lb, us, vs, ue, ve, n[0], n[1], n[2]);
            return;
        }

        boolean fullV = (tile == PIPE || tile == BAND);
        if (fullV) {
            float vs = v0 + PAD;
            float ve = v0 + TILE_V - PAD;
            for (double a = 0; a < la - 1e-6; a += 1) {
                double ea = Math.min(1, la - a);
                float us = u0 + PAD;
                float ue = u0 + TILE_U * (float) ea - PAD;
                emitFaceQuad(ox, oy, oz, ua, ub, a, 0, ea, lb, us, vs, ue, ve, n[0], n[1], n[2]);
            }
            return;
        }

        // Horizontally uniform tiles: tile ONLY along vertical b axis
        if (tile == VENT_SLATS || tile == COIL_H) {
            float us = u0 + PAD;
            float ue = u0 + TILE_U - PAD;
            for (double b = 0; b < lb - 1e-6; b += 1) {
                double eb = Math.min(1, lb - b);
                float vs = v0 + TILE_V * (float) (1 - eb) + PAD;
                float ve = v0 + TILE_V - PAD;
                emitFaceQuad(ox, oy, oz, ua, ub, 0, b, la, eb, us, vs, ue, ve, n[0], n[1], n[2]);
            }
            return;
        }

        // Vertically uniform tiles: tile ONLY along horizontal a axis
        if (tile == COIL_V) {
            float vs = v0 + PAD;
            float ve = v0 + TILE_V - PAD;
            for (double a = 0; a < la - 1e-6; a += 1) {
                double ea = Math.min(1, la - a);
                float us = u0 + PAD;
                float ue = u0 + TILE_U * (float) ea - PAD;
                emitFaceQuad(ox, oy, oz, ua, ub, a, 0, ea, lb, us, vs, ue, ve, n[0], n[1], n[2]);
            }
            return;
        }

        for (double a = 0; a < la - 1e-6; a += 1) {
            double ea = Math.min(1, la - a);
            for (double b = 0; b < lb - 1e-6; b += 1) {
                double eb = Math.min(1, lb - b);
                float us = u0 + PAD;
                float ue = u0 + TILE_U * (float) ea - PAD;
                float vs = v0 + TILE_V * (float) (1 - eb) + PAD;
                float ve = v0 + TILE_V - PAD;
                emitFaceQuad(ox, oy, oz, ua, ub, a, b, ea, eb, us, vs, ue, ve, n[0], n[1], n[2]);
            }
        }
    }

    /**
     * Emits an oriented quad with corners ordered around the face (p0 bottom-left, p1 bottom-right, p2 top-right, p3 top-left).
     * Automatically reverses winding if (p1 - p0) x (p3 - p0) disagrees with the provided outward normal.
     */
    void quad(double x0, double y0, double z0, double x1, double y1, double z1,
              double x2, double y2, double z2, double x3, double y3, double z3,
              float nx, float ny, float nz, double uSpan, double vSpan, int tile) {
        if ((tile == GLASS) != glassPass) {
            return;
        }
        float u0 = (tile % 4) * TILE_U;
        float v0 = (tile / 4) * TILE_V;
        double ea = com.itmecasey.arc_energy.Java17.clamp(uSpan, 0.01, 1.0);
        double eb = com.itmecasey.arc_energy.Java17.clamp(vSpan, 0.01, 1.0);
        float us = u0 + PAD;
        float ue = u0 + TILE_U * (float) ea - PAD;
        float vs = v0 + TILE_V * (float) (1.0 - eb) + PAD;
        float ve = v0 + TILE_V - PAD;

        double ax = x1 - x0, ay = y1 - y0, az = z1 - z0;
        double bx = x3 - x0, by = y3 - y0, bz = z3 - z0;
        double cx = ay * bz - az * by;
        double cy = az * bx - ax * bz;
        double cz = ax * by - ay * bx;
        boolean ccw = (cx * nx + cy * ny + cz * nz) >= 0;
        if (flip) {
            ccw = !ccw;
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        if (ccw) {
            emitQuad(
                    (float) x0, (float) y0, (float) z0, us, ve,
                    (float) x1, (float) y1, (float) z1, ue, ve,
                    (float) x2, (float) y2, (float) z2, ue, vs,
                    (float) x3, (float) y3, (float) z3, us, vs,
                    nx, ny, nz);
        } else {
            emitQuad(
                    (float) x3, (float) y3, (float) z3, us, vs,
                    (float) x2, (float) y2, (float) z2, ue, vs,
                    (float) x1, (float) y1, (float) z1, ue, ve,
                    (float) x0, (float) y0, (float) z0, us, ve,
                    nx, ny, nz);
        }
    }

    private void emitFaceQuad(double ox, double oy, double oz, double[] ua, double[] ub,
                              double a, double b, double ea, double eb,
                              float us, float vs, float ue, float ve,
                              float nx, float ny, float nz) {
        float x0 = (float) (ox + ua[0] * a + ub[0] * b);
        float y0 = (float) (oy + ua[1] * a + ub[1] * b);
        float z0 = (float) (oz + ua[2] * a + ub[2] * b);
        float x1 = (float) (ox + ua[0] * (a + ea) + ub[0] * b);
        float y1 = (float) (oy + ua[1] * (a + ea) + ub[1] * b);
        float z1 = (float) (oz + ua[2] * (a + ea) + ub[2] * b);
        float x2 = (float) (ox + ua[0] * (a + ea) + ub[0] * (b + eb));
        float y2 = (float) (oy + ua[1] * (a + ea) + ub[1] * (b + eb));
        float z2 = (float) (oz + ua[2] * (a + ea) + ub[2] * (b + eb));
        float x3 = (float) (ox + ua[0] * a + ub[0] * (b + eb));
        float y3 = (float) (oy + ua[1] * a + ub[1] * (b + eb));
        float z3 = (float) (oz + ua[2] * a + ub[2] * (b + eb));
        if (!flip) {
            emitQuad(x0, y0, z0, us, ve, x1, y1, z1, ue, ve, x2, y2, z2, ue, vs, x3, y3, z3, us, vs, nx, ny, nz);
        } else {
            emitQuad(x3, y3, z3, us, vs, x2, y2, z2, ue, vs, x1, y1, z1, ue, ve, x0, y0, z0, us, ve, nx, ny, nz);
        }
    }

    private void emitQuad(float x0, float y0, float z0, float u0, float v0,
                          float x1, float y1, float z1, float u1, float v1,
                          float x2, float y2, float z2, float u2, float v2,
                          float x3, float y3, float z3, float u3, float v3,
                          float nx, float ny, float nz) {
        if (recording) {
            ensureCapacity(rQuads + 1);
            int p = rQuads * 12;
            rXyz[p] = x0; rXyz[p + 1] = y0; rXyz[p + 2] = z0;
            rXyz[p + 3] = x1; rXyz[p + 4] = y1; rXyz[p + 5] = z1;
            rXyz[p + 6] = x2; rXyz[p + 7] = y2; rXyz[p + 8] = z2;
            rXyz[p + 9] = x3; rXyz[p + 10] = y3; rXyz[p + 11] = z3;
            int t = rQuads * 8;
            rUv[t] = u0; rUv[t + 1] = v0;
            rUv[t + 2] = u1; rUv[t + 3] = v1;
            rUv[t + 4] = u2; rUv[t + 5] = v2;
            rUv[t + 6] = u3; rUv[t + 7] = v3;
            int n = rQuads * 3;
            rNrm[n] = nx; rNrm[n + 1] = ny; rNrm[n + 2] = nz;
            rArgb[rQuads] = color;
            rFb[rQuads] = (light == FULL_BRIGHT);
            rQuads++;
            return;
        }
        int cr = (color >> 16) & 0xFF, cg = (color >> 8) & 0xFF, cb = color & 0xFF, ca = (color >>> 24) & 0xFF;
        out.vertex(pose.pose(), x0, y0, z0).color(cr, cg, cb, ca).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        out.vertex(pose.pose(), x1, y1, z1).color(cr, cg, cb, ca).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        out.vertex(pose.pose(), x2, y2, z2).color(cr, cg, cb, ca).uv(u2, v2).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        out.vertex(pose.pose(), x3, y3, z3).color(cr, cg, cb, ca).uv(u3, v3).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
    }

    private void ensureCapacity(int needed) {
        if (needed <= rArgb.length) {
            return;
        }
        int next = Math.max(needed, rArgb.length * 2);
        rXyz = Arrays.copyOf(rXyz, next * 12);
        rUv = Arrays.copyOf(rUv, next * 8);
        rNrm = Arrays.copyOf(rNrm, next * 3);
        rArgb = Arrays.copyOf(rArgb, next);
        rFb = Arrays.copyOf(rFb, next);
    }
}
