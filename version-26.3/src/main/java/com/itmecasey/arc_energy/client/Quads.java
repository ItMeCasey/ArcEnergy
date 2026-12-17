package com.itmecasey.arc_energy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Textured boxes out of the structure atlas, with each face fitted to its size so no seams show. */
final class Quads {
    static final int PANEL = 0, VENT = 1, TRIM = 2, BAND = 3, RIBS = 4, FLAT = 5, GLASS = 6, CYAN = 7, VIOLET = 8, DARK = 9, CONSOLE = 10,
            PIPE = 11, TRUSS = 12, PILLAR = 13, FOOT = 14, CAP = 15;
    static final int FULL_BRIGHT = 15728880;

    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    int light;
    int color = 0xFFFFFFFF;
    /** Which pass this is: the glass goes in its own, translucent one. */
    boolean glassPass;

    Quads(PoseStack.Pose pose, VertexConsumer out, int light) {
        this.pose = pose;
        this.out = out;
        this.light = light;
    }

    /** All six faces. {@code cell} is the size in blocks one copy of the tile covers; 0 stretches the tile over each face once. */
    void box(double x0, double y0, double z0, double x1, double y1, double z1, int tile, double cell) {
        face(0, x0, y0, z0, x1, y1, z1, tile, cell, 0, 0, -1, true);
        face(1, x0, y0, z0, x1, y1, z1, tile, cell, 0, 0, 1, true);
        face(2, x0, y0, z0, x1, y1, z1, tile, cell, -1, 0, 0, true);
        face(3, x0, y0, z0, x1, y1, z1, tile, cell, 1, 0, 0, true);
        face(4, x0, y0, z0, x1, y1, z1, tile, cell, 0, 1, 0, true);
        face(5, x0, y0, z0, x1, y1, z1, tile, cell, 0, -1, 0, true);
    }

    /** One face of a box, by index: 0 north, 1 south, 2 west, 3 east, 4 up, 5 down. */
    void side(int face, double x0, double y0, double z0, double x1, double y1, double z1, int tile, double cell) {
        int[][] normal = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        face(face, x0, y0, z0, x1, y1, z1, tile, cell, normal[face][0], normal[face][1], normal[face][2], true);
    }

    /** The inside of a box: faces turned to look inward. */
    void inside(double x0, double y0, double z0, double x1, double y1, double z1, int tile, double cell) {
        face(0, x0, y0, z0, x1, y1, z1, tile, cell, 0, 0, 1, false);
        face(1, x0, y0, z0, x1, y1, z1, tile, cell, 0, 0, -1, false);
        face(2, x0, y0, z0, x1, y1, z1, tile, cell, 1, 0, 0, false);
        face(3, x0, y0, z0, x1, y1, z1, tile, cell, -1, 0, 0, false);
        face(4, x0, y0, z0, x1, y1, z1, tile, cell, 0, -1, 0, false);
        face(5, x0, y0, z0, x1, y1, z1, tile, cell, 0, 1, 0, false);
    }

    private void face(int f, double x0, double y0, double z0, double x1, double y1, double z1, int tile, double cell, int nx, int ny, int nz,
            boolean outward) {
        double[] a;
        double[] b;
        double[] origin;
        double[] ua;
        double[] ub;
        switch (f) {
            case 0 -> { origin = new double[] {x1, y0, z0}; ua = new double[] {-1, 0, 0}; ub = new double[] {0, 1, 0}; a = new double[] {x1 - x0}; b = new double[] {y1 - y0}; }
            case 1 -> { origin = new double[] {x0, y0, z1}; ua = new double[] {1, 0, 0}; ub = new double[] {0, 1, 0}; a = new double[] {x1 - x0}; b = new double[] {y1 - y0}; }
            case 2 -> { origin = new double[] {x0, y0, z0}; ua = new double[] {0, 0, 1}; ub = new double[] {0, 1, 0}; a = new double[] {z1 - z0}; b = new double[] {y1 - y0}; }
            case 3 -> { origin = new double[] {x1, y0, z1}; ua = new double[] {0, 0, -1}; ub = new double[] {0, 1, 0}; a = new double[] {z1 - z0}; b = new double[] {y1 - y0}; }
            case 4 -> { origin = new double[] {x0, y1, z1}; ua = new double[] {1, 0, 0}; ub = new double[] {0, 0, -1}; a = new double[] {x1 - x0}; b = new double[] {z1 - z0}; }
            default -> { origin = new double[] {x0, y0, z0}; ua = new double[] {1, 0, 0}; ub = new double[] {0, 0, 1}; a = new double[] {x1 - x0}; b = new double[] {z1 - z0}; }
        }
        if ((tile == GLASS) != glassPass) {
            return;
        }
        double la = a[0];
        double lb = b[0];
        if (la <= 0 || lb <= 0) {
            return;
        }
        int na = cell <= 0 ? 1 : Math.max(1, (int) Math.round(la / cell));
        int nb = cell <= 0 ? 1 : Math.max(1, (int) Math.round(lb / cell));
        float u0 = (tile % 4) * 0.25F + 0.002F;
        float v0 = (tile / 4) * 0.25F + 0.002F;
        float u1 = u0 + 0.246F;
        float v1 = v0 + 0.246F;
        for (int i = 0; i < na; i++) {
            for (int j = 0; j < nb; j++) {
                double sa0 = la * i / na;
                double sa1 = la * (i + 1) / na;
                double sb0 = lb * j / nb;
                double sb1 = lb * (j + 1) / nb;
                double[][] p = new double[4][];
                p[0] = point(origin, ua, ub, sa0, sb0);
                p[1] = point(origin, ua, ub, sa1, sb0);
                p[2] = point(origin, ua, ub, sa1, sb1);
                p[3] = point(origin, ua, ub, sa0, sb1);
                float[][] uv = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
                for (int k = 0; k < 4; k++) {
                    int idx = outward ? k : 3 - k;
                    vertex(p[idx], uv[idx], nx, ny, nz);
                }
            }
        }
    }

    private static double[] point(double[] o, double[] ua, double[] ub, double a, double b) {
        return new double[] {o[0] + ua[0] * a + ub[0] * b, o[1] + ua[1] * a + ub[1] * b, o[2] + ua[2] * a + ub[2] * b};
    }

    private void vertex(double[] p, float[] uv, int nx, int ny, int nz) {
        out.addVertex(pose, (float) p[0], (float) p[1], (float) p[2]).setColor(color).setUv(uv[0], uv[1])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
