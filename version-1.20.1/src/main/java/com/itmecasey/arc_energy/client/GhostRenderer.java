package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Blueprint;
import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Renders holographic ghost blocks and wrong-block highlights for unformed multiblock controllers. */
public final class GhostRenderer {
    private static final ResourceLocation TEX_CASING = tex("reactor_casing");
    private static final ResourceLocation TEX_GLASS = tex("arc_glass");
    private static final ResourceLocation TEX_COIL = tex("coil_core");
    private static final ResourceLocation TEX_COIL_TOP = tex("coil_core_top");
    private static final ResourceLocation TEX_FRAME = tex("stabilizer_frame");
    private static final ResourceLocation TEX_BUS = tex("matrix_bus");
    private static final ResourceLocation TEX_BUS_TOP = tex("matrix_bus_top");
    private static final ResourceLocation TEX_CTRL_REACTOR = tex("reactor_controller");
    private static final ResourceLocation TEX_CTRL_CAPACITOR = tex("capacitor_controller");
    private static final ResourceLocation TEX_CTRL_SUBSTATION = tex("substation_controller");

    private static final float[][] NORMAL = {
            {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}
    };
    private static final float[][] UA = {
            {-1, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {1, 0, 0}
    };
    private static final float[][] UB = {
            {0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}
    };

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(ModContent.MODID, "textures/block/" + name + ".png");
    }

    private record CachedEval(long gameTime, int guideVersion, Blueprint.Plan plan, Blueprint.Evaluation eval) {
    }

    private static final WeakHashMap<ControllerBlockEntity, CachedEval> CACHE = new WeakHashMap<>();

    private GhostRenderer() {
    }

    /** Returns a cached live evaluation (refreshed every 4 game ticks or on guideVersion change). */
    public static synchronized Blueprint.Evaluation evaluateLive(ControllerBlockEntity controller) {
        Level level = controller.getLevel();
        if (level == null || controller.formed()) {
            CACHE.remove(controller);
            return null;
        }
        long now = level.getGameTime();
        int version = controller.guideVersion();
        CachedEval cached = CACHE.get(controller);
        if (cached != null && cached.guideVersion == version && now - cached.gameTime < 4 && now >= cached.gameTime) {
            return cached.eval;
        }
        Blueprint.Plan plan = controller.activePlan();
        int w = plan.w(), h = plan.h(), d = plan.d();
        byte[] actual = new byte[w * h * d];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < d; z++) {
                for (int x = 0; x < w; x++) {
                    pos.set(plan.minX() + x, plan.minY() + y, plan.minZ() + z);
                    actual[x + z * w + y * w * d] = level.isLoaded(pos)
                            ? ControllerBlockEntity.partKindOf(level.getBlockState(pos))
                            : Blueprint.AIR;
                }
            }
        }
        Blueprint.Evaluation eval = Blueprint.evaluate(plan, actual, controller.hasRepairSnapshot(), controller.guideFull());
        CACHE.put(controller, new CachedEval(now, version, plan, eval));
        return eval;
    }

    static void render(ControllerBlockEntity controller, PoseStack poseStack, MultiBufferSource buffers) {
        Level level = controller.getLevel();
        if (level == null || controller.formed() || !controller.guideEnabled()) {
            return;
        }
        Blueprint.Evaluation eval = evaluateLive(controller);
        if (eval == null || eval.ghosts().isEmpty()) {
            return;
        }
        Blueprint.Plan plan = controller.activePlan();
        BlockPos ghostOrigin = new BlockPos(plan.minX() - controller.getBlockPos().getX(),
                plan.minY() - controller.getBlockPos().getY(),
                plan.minZ() - controller.getBlockPos().getZ());
        boolean repairMode = controller.hasRepairSnapshot();
        long ghostTime = level.getGameTime();
        List<Blueprint.GhostCell> ghosts = eval.ghosts();
        List<Blueprint.GhostCell> casing = new ArrayList<>();
        List<Blueprint.GhostCell> glass = new ArrayList<>();
        List<Blueprint.GhostCell> coil = new ArrayList<>();
        List<Blueprint.GhostCell> frame = new ArrayList<>();
        List<Blueprint.GhostCell> bus = new ArrayList<>();
        List<Blueprint.GhostCell> ctrl = new ArrayList<>();
        List<Blueprint.GhostCell> repairOutline = repairMode ? new ArrayList<>() : null;
        List<Blueprint.GhostCell> wrong = new ArrayList<>();

        for (Blueprint.GhostCell cell : ghosts) {
            if (cell.wrong()) {
                wrong.add(cell);
                continue;
            }
            if (repairOutline != null) {
                repairOutline.add(cell);
            }
            switch (cell.expected()) {
                case Blueprint.CASING -> casing.add(cell);
                case Blueprint.GLASS -> glass.add(cell);
                case Blueprint.COIL -> coil.add(cell);
                case Blueprint.FRAME -> frame.add(cell);
                case Blueprint.BUS -> bus.add(cell);
                case Blueprint.CONTROLLER -> ctrl.add(cell);
                default -> {
                }
            }
        }

        float pulse = (float) (0.5 + 0.5 * Math.sin(ghostTime * 0.12));
        int holoColor;
        if (repairMode) {
            int a = Math.round(0xAA + pulse * (0xCC - 0xAA));
            holoColor = (a << 24) | 0xFFE8B8;
        } else {
            int a = Math.round(0x88 + pulse * (0xA6 - 0x88));
            holoColor = (a << 24) | 0xCCF2FF;
        }

        poseStack.pushPose();
        poseStack.translate(ghostOrigin.getX(), ghostOrigin.getY(), ghostOrigin.getZ());

        float inset = 0.06f;
        emitUniformBatch(poseStack, buffers, TEX_CASING, casing, inset, holoColor);
        emitUniformBatch(poseStack, buffers, TEX_GLASS, glass, inset, holoColor);
        emitUniformBatch(poseStack, buffers, TEX_FRAME, frame, inset, holoColor);
        ResourceLocation ctrlTex = controller.kind == Kind.CAPACITOR ? TEX_CTRL_CAPACITOR
                : controller.kind == Kind.SUBSTATION ? TEX_CTRL_SUBSTATION : TEX_CTRL_REACTOR;
        emitUniformBatch(poseStack, buffers, ctrlTex, ctrl, inset, holoColor);

        emitSplitBatch(poseStack, buffers, TEX_COIL, TEX_COIL_TOP, coil, inset, holoColor);
        emitSplitBatch(poseStack, buffers, TEX_BUS, TEX_BUS_TOP, bus, inset, holoColor);

        if (repairOutline != null && !repairOutline.isEmpty()) {
            int oa = Math.round(0x66 + pulse * (0xAA - 0x66));
            emitUniformBatch(poseStack, buffers, TEX_GLASS, repairOutline, 0.02f, (oa << 24) | 0xFFB428);
        }
        if (!wrong.isEmpty()) {
            int wa = Math.round(0x99 + pulse * (0xDD - 0x99));
            emitUniformBatch(poseStack, buffers, TEX_GLASS, wrong, -0.015f, (wa << 24) | 0xFF2828);
        }

        poseStack.popPose();
    }

    private static void emitUniformBatch(PoseStack poseStack, MultiBufferSource buffers,
                                         ResourceLocation texture, List<Blueprint.GhostCell> cells,
                                         float inset, int color) {
        if (cells.isEmpty()) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucent(texture));
        PoseStack.Pose pose = poseStack.last();
        for (Blueprint.GhostCell cell : cells) {
            emitBox(pose, buffer, cell.x() + inset, cell.y() + inset, cell.z() + inset,
                    cell.x() + 1.0f - inset, cell.y() + 1.0f - inset, cell.z() + 1.0f - inset,
                    color, 0, 6);
        }
    }

    private static void emitSplitBatch(PoseStack poseStack, MultiBufferSource buffers,
                                       ResourceLocation sideTex, ResourceLocation topTex,
                                       List<Blueprint.GhostCell> cells, float inset, int color) {
        if (cells.isEmpty()) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer sideBuf = buffers.getBuffer(RenderType.entityTranslucent(sideTex));
        for (Blueprint.GhostCell cell : cells) {
            emitBox(pose, sideBuf, cell.x() + inset, cell.y() + inset, cell.z() + inset,
                    cell.x() + 1.0f - inset, cell.y() + 1.0f - inset, cell.z() + 1.0f - inset,
                    color, 0, 4);
        }
        VertexConsumer topBuf = buffers.getBuffer(RenderType.entityTranslucent(topTex));
        for (Blueprint.GhostCell cell : cells) {
            emitBox(pose, topBuf, cell.x() + inset, cell.y() + inset, cell.z() + inset,
                    cell.x() + 1.0f - inset, cell.y() + 1.0f - inset, cell.z() + 1.0f - inset,
                    color, 4, 6);
        }
    }

    /** Matches Quads.side(...) face indices and outward CCW winding exactly. */
    private static void emitBox(PoseStack.Pose pose, VertexConsumer out,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int color, int faceStart, int faceEnd) {
        Matrix4f m = pose.pose();
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02();
        float m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
        float m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
        float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
        Matrix3f nm = pose.normal();
        float n00 = nm.m00(), n01 = nm.m01(), n02 = nm.m02();
        float n10 = nm.m10(), n11 = nm.m11(), n12 = nm.m12();
        float n20 = nm.m20(), n21 = nm.m21(), n22 = nm.m22();

        for (int face = faceStart; face < faceEnd; face++) {
            float ox, oy, oz, la, lb;
            switch (face) {
                case 0 -> { ox = x1; oy = y0; oz = z0; la = x1 - x0; lb = y1 - y0; }
                case 1 -> { ox = x0; oy = y0; oz = z1; la = x1 - x0; lb = y1 - y0; }
                case 2 -> { ox = x0; oy = y0; oz = z0; la = z1 - z0; lb = y1 - y0; }
                case 3 -> { ox = x1; oy = y0; oz = z1; la = z1 - z0; lb = y1 - y0; }
                case 4 -> { ox = x0; oy = y1; oz = z1; la = x1 - x0; lb = z1 - z0; }
                default -> { ox = x0; oy = y0; oz = z0; la = x1 - x0; lb = z1 - z0; }
            }
            float[] ua = UA[face];
            float[] ub = UB[face];
            float[] n = NORMAL[face];
            float tnx = n00 * n[0] + n10 * n[1] + n20 * n[2];
            float tny = n01 * n[0] + n11 * n[1] + n21 * n[2];
            float tnz = n02 * n[0] + n12 * n[1] + n22 * n[2];

            vertex(out, m00, m01, m02, m10, m11, m12, m20, m21, m22, m30, m31, m32,
                    ox, oy, oz, 0f, 1f, color, tnx, tny, tnz);
            vertex(out, m00, m01, m02, m10, m11, m12, m20, m21, m22, m30, m31, m32,
                    ox + ua[0] * la, oy + ua[1] * la, oz + ua[2] * la, 1f, 1f, color, tnx, tny, tnz);
            vertex(out, m00, m01, m02, m10, m11, m12, m20, m21, m22, m30, m31, m32,
                    ox + ua[0] * la + ub[0] * lb, oy + ua[1] * la + ub[1] * lb, oz + ua[2] * la + ub[2] * lb, 1f, 0f, color, tnx, tny, tnz);
            vertex(out, m00, m01, m02, m10, m11, m12, m20, m21, m22, m30, m31, m32,
                    ox + ub[0] * lb, oy + ub[1] * lb, oz + ub[2] * lb, 0f, 0f, color, tnx, tny, tnz);
        }
    }

    private static void vertex(VertexConsumer out,
                               float m00, float m01, float m02,
                               float m10, float m11, float m12,
                               float m20, float m21, float m22,
                               float m30, float m31, float m32,
                               float x, float y, float z, float u, float v,
                               int color, float nx, float ny, float nz) {
        float tx = m00 * x + m10 * y + m20 * z + m30;
        float ty = m01 * x + m11 * y + m21 * z + m31;
        float tz = m02 * x + m12 * y + m22 * z + m32;
        out.vertex(tx, ty, tz)
                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, (color >>> 24) & 0xFF)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(Quads.FULL_BRIGHT)
                .normal(nx, ny, nz)
                .endVertex();
    }
}
