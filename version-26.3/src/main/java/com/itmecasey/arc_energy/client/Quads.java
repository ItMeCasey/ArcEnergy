package com.itmecasey.arc_energy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Textured boxes out of the structure atlas. One tile covers one block (32 texels), and a face of any size takes as many whole tiles as
 * fit and a cut piece of the next, so nothing is ever stretched.
 */
final class Quads {
    static final int PLATE = 0, VENT = 1, TRIM = 2, BAND = 3, COIL = 4, FOOT = 5, GLASS = 6, CYAN = 7, VIOLET = 8, DARK = 9, CONSOLE = 10,
            PORT = 11, TRUSS = 12, PILLAR = 13, CAP = 14, AMBER = 15, CONSOLE2 = 16, PORT2 = 17, COIL_H = 18,
            C_BOTTOM = 20, C_BAND = 21, C_VENT_HALF = 22, C_PILLAR = 23, C_TRUSS = 24, C_CROSS = 25, C_VENT_SQUARE = 26, C_OCTAGON = 27,
            C_OCTAGON_GOLD = 28, C_PLAIN = 29, C_BAND_CROSS = 30, C_VENT_BIG = 31, C_PIPE = 32;
    static final int FULL_BRIGHT = 15728880;

    private static final float TILE_U = 0.25F;
    private static final float TILE_V = 1F / 9F;
    private static final float PAD = 0.0015F;

    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    int light;
    int color = 0xFFFFFFFF;
    /** Which pass this is: the clear glass goes in its own, translucent one. */
    boolean glassPass;
    /** Draws the faces turned the other way, to show the inside of a wall. */
    boolean flip;

    Quads(PoseStack.Pose pose, VertexConsumer out, int light) {
        this.pose = pose;
        this.out = out;
        this.light = light;
    }

    /** All six faces of a box. */
    void box(double x0, double y0, double z0, double x1, double y1, double z1, int tile) {
        for (int face = 0; face < 6; face++) {
            side(face, x0, y0, z0, x1, y1, z1, tile);
        }
    }

    private static final int[][] NORMAL = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};

    /** One face of a box, by index: 0 north, 1 south, 2 west, 3 east, 4 up, 5 down. */
    void side(int face, double x0, double y0, double z0, double x1, double y1, double z1, int tile) {
        if ((tile == GLASS) != glassPass) {
            return;
        }
        double ox, oy, oz;
        double[] ua;
        double[] ub;
        double la;
        double lb;
        switch (face) {
            case 0 -> { ox = x1; oy = y0; oz = z0; ua = new double[] {-1, 0, 0}; ub = new double[] {0, 1, 0}; la = x1 - x0; lb = y1 - y0; }
            case 1 -> { ox = x0; oy = y0; oz = z1; ua = new double[] {1, 0, 0}; ub = new double[] {0, 1, 0}; la = x1 - x0; lb = y1 - y0; }
            case 2 -> { ox = x0; oy = y0; oz = z0; ua = new double[] {0, 0, 1}; ub = new double[] {0, 1, 0}; la = z1 - z0; lb = y1 - y0; }
            case 3 -> { ox = x1; oy = y0; oz = z1; ua = new double[] {0, 0, -1}; ub = new double[] {0, 1, 0}; la = z1 - z0; lb = y1 - y0; }
            case 4 -> { ox = x0; oy = y1; oz = z1; ua = new double[] {1, 0, 0}; ub = new double[] {0, 0, -1}; la = x1 - x0; lb = z1 - z0; }
            default -> { ox = x0; oy = y0; oz = z0; ua = new double[] {1, 0, 0}; ub = new double[] {0, 0, 1}; la = x1 - x0; lb = z1 - z0; }
        }
        if (la <= 1e-6 || lb <= 1e-6) {
            return;
        }
        float u0 = (tile % 4) * TILE_U;
        float v0 = (tile / 4) * TILE_V;
        int[] n = NORMAL[face];
        for (double a = 0; a < la - 1e-6; a += 1) {
            double ea = Math.min(1, la - a);
            for (double b = 0; b < lb - 1e-6; b += 1) {
                double eb = Math.min(1, lb - b);
                // a piece shorter than a block shows that much of the tile, not all of it squeezed in
                float us = u0 + PAD;
                float ue = u0 + TILE_U * (float) ea - PAD;
                float vs = v0 + TILE_V * (float) (1 - eb) + PAD;
                float ve = v0 + TILE_V - PAD;
                int[] m = flip ? new int[] {-n[0], -n[1], -n[2]} : n;
                if (!flip) {
                    vertex(ox, oy, oz, ua, ub, a, b, us, ve, m);
                    vertex(ox, oy, oz, ua, ub, a + ea, b, ue, ve, m);
                    vertex(ox, oy, oz, ua, ub, a + ea, b + eb, ue, vs, m);
                    vertex(ox, oy, oz, ua, ub, a, b + eb, us, vs, m);
                } else {
                    vertex(ox, oy, oz, ua, ub, a, b + eb, us, vs, m);
                    vertex(ox, oy, oz, ua, ub, a + ea, b + eb, ue, vs, m);
                    vertex(ox, oy, oz, ua, ub, a + ea, b, ue, ve, m);
                    vertex(ox, oy, oz, ua, ub, a, b, us, ve, m);
                }
            }
        }
    }

    private void vertex(double ox, double oy, double oz, double[] ua, double[] ub, double a, double b, float u, float v, int[] n) {
        out.addVertex(pose, (float) (ox + ua[0] * a + ub[0] * b), (float) (oy + ua[1] * a + ub[1] * b), (float) (oz + ua[2] * a + ub[2] * b))
                .setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n[0], n[1], n[2]);
    }
}
