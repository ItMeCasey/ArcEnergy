package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws a complete pylon as one tower: plinth, posts, trusses, coils and a crown that arcs. */
public final class PylonRenderer implements BlockEntityRenderer<PylonBlockEntity, PylonRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        int masts;
        boolean sending;
        float time;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PylonBlockEntity pylon, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(pylon, state, breakProgress);
        state.masts = pylon.masts();
        state.sending = pylon.active() != 0;
        state.time = pylon.getLevel() == null ? 0 : pylon.getLevel().getGameTime() % 24000L + partialTicks;
        PylonArcs.track(pylon);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.masts == 0) {
            return;
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(StructureRenderer.ATLAS), (pose, buffer) -> {
            Quads q = new Quads(pose, buffer, state.lightCoords);
            tower(q, state.masts + 2, state.sending, state.time);
        });
    }

    private static void tower(Quads q, int blocks, boolean sending, float time) {
        double h = blocks;
        // plinth, wider than the block so the base reads as one footing
        q.box(-0.45, 0, -0.45, 1.45, 0.45, 1.45, Quads.FOOT, 1);
        q.box(-0.3, 0.45, -0.3, 1.3, 1.0, 1.3, Quads.PANEL, 1);
        q.box(-0.1, 1.0, -0.1, 1.1, 1.18, 1.1, Quads.CAP, 0);
        // four posts with brass collars every two blocks
        double[] at = {0.08, 0.76};
        for (double x : at) {
            for (double z : at) {
                q.box(x, 1.0, z, x + 0.16, h - 0.4, z + 0.16, Quads.PILLAR, 1);
            }
        }
        for (double y = 1.6; y < h - 0.7; y += 2) {
            q.box(0.03, y, 0.03, 0.97, y + 0.22, 0.97, Quads.BAND, 1);
        }
        // truss panels between the posts, and the copper coil section in the middle
        for (double y = 1.18; y < h - 0.6; y += 1) {
            double top = Math.min(y + 1, h - 0.4);
            boolean coil = y > h * 0.35 && y < h * 0.7;
            int tile = coil ? Quads.RIBS : Quads.TRUSS;
            double inset = coil ? 0.12 : 0.18;
            if (top - y > 0.2) {
                q.box(inset, y, inset, 1 - inset, top, 1 - inset, tile, 1);
            }
        }
        // the energy core running up the middle
        int save = q.light;
        int color = q.color;
        q.light = Quads.FULL_BRIGHT;
        q.color = sending ? 0xFFFFFFFF : 0xFF4A5A66;
        q.box(0.38, 1.18, 0.38, 0.62, h - 0.5, 0.62, Quads.CYAN, 1);
        // crown: coil blocks on each side, four prongs and a glowing head
        q.light = save;
        q.color = color;
        q.box(-0.05, h - 0.4, -0.05, 1.05, h - 0.2, 1.05, Quads.TRIM, 0);
        for (int i = 0; i < 4; i++) {
            double ox = i % 2 == 0 ? -0.18 : 0.74;
            double oz = i < 2 ? -0.18 : 0.74;
            q.box(ox, h - 0.2, oz, ox + 0.44, h + 0.35, oz + 0.44, Quads.RIBS, 1);
            q.box(ox + 0.15, h + 0.35, oz + 0.15, ox + 0.29, h + 0.85, oz + 0.29, Quads.PILLAR, 0);
        }
        q.light = Quads.FULL_BRIGHT;
        q.color = sending ? 0xFFFFFFFF : 0xFF6A7A86;
        double pulse = sending ? 0.05 * Math.sin(time * 0.6) : 0;
        q.box(0.34 - pulse, h - 0.2, 0.34 - pulse, 0.66 + pulse, h + 0.45 + pulse, 0.66 + pulse, Quads.CYAN, 0);
        q.light = save;
        q.color = color;
    }

    // no @Override: only NeoForge has this on the renderer
    public net.minecraft.world.phys.AABB getRenderBoundingBox(PylonBlockEntity pylon) {
        return pylon.getRenderBoundingBox();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
