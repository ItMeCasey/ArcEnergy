package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws a complete formed pylon as one cohesive tower: static geometry cached for chunk sections, pulsing orb drawn only when sending. */
public final class PylonRenderer implements BlockEntityRenderer<PylonBlockEntity, PylonRenderer.State> {
    private static final Map<Integer, Quads.BakedMesh> CACHE = new HashMap<>();

    public static synchronized Quads.BakedMesh getOrBake(int masts, boolean sending) {
        int key = (masts << 1) | (sending ? 1 : 0);
        Quads.BakedMesh cached = CACHE.get(key);
        if (cached == null) {
            Quads rec = new Quads(false);
            staticTower(rec, masts + 2, sending);
            cached = rec.finish();
            CACHE.put(key, cached);
        }
        return cached;
    }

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
        if (StructureRenderer.sectionBaked) {
            StructureSections.syncPylon(pylon);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.masts == 0) {
            return;
        }
        if (StructureRenderer.sectionBaked) {
            if (!state.sending) {
                return;
            }
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(StructureRenderer.ATLAS), (pose, buffer) -> {
                Quads q = new Quads(pose, buffer, state.lightCoords);
                pulsingOrb(q, state.masts + 2, state.time);
            });
            return;
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(StructureRenderer.ATLAS), (pose, buffer) -> {
            Quads q = new Quads(pose, buffer, state.lightCoords);
            staticTower(q, state.masts + 2, state.sending);
            if (state.sending) {
                pulsingOrb(q, state.masts + 2, state.time);
            }
        });
    }

    static void staticTower(Quads q, int blocks, boolean sending) {
        double h = blocks;
        // Stepped footing plinth + 4 heavy corner feet
        q.box(-0.42, 0.0, -0.42, 1.42, 0.38, 1.42, Quads.DARK);
        q.box(-0.28, 0.38, -0.28, 1.28, 0.96, 1.28, Quads.PLATE_TRIM);
        q.box(-0.12, 0.96, -0.12, 1.12, 1.18, 1.12, Quads.TRIM);
        for (double fx : new double[] {-0.38, 1.06}) {
            for (double fz : new double[] {-0.38, 1.06}) {
                q.box(fx, 0.02, fz, fx + 0.32, 0.72, fz + 0.32, Quads.PILLAR_END);
            }
        }

        // Four corner vertical struts + brass collars every 2 blocks
        double[] at = {0.06, 0.78};
        for (double x : at) {
            for (double z : at) {
                q.box(x, 1.18, z, x + 0.16, h - 0.35, z + 0.16, Quads.PILLAR_FACE);
            }
        }
        for (double y = 1.75; y < h - 0.75; y += 2.0) {
            q.box(0.02, y, 0.02, 0.98, y + 0.22, 0.98, Quads.BAND);
        }

        // Internal structural truss & copper coil band in the middle of tall pylons
        boolean hasCoilSection = blocks >= 5;
        double coilLow = h * 0.36;
        double coilHigh = h * 0.68;
        for (double y = 1.18; y < h - 0.40; y += 1.0) {
            double top = Math.min(y + 1.0, h - 0.35);
            if (top - y <= 0.18) {
                continue;
            }
            boolean coil = hasCoilSection && y >= coilLow && y <= coilHigh;
            int tile = coil ? Quads.COIL_V : Quads.TRUSS;
            double inset = coil ? 0.13 : 0.20;
            q.box(inset, y, inset, 1.0 - inset, top, 1.0 - inset, tile);
        }
        if (hasCoilSection) {
            q.box(0.05, coilLow - 0.08, 0.05, 0.95, coilLow + 0.06, 0.95, Quads.TRIM);
            q.box(0.05, coilHigh, 0.05, 0.95, coilHigh + 0.14, 0.95, Quads.TRIM);
        }

        // Continuous glowing central energy spine
        int save = q.light;
        int color = q.color;
        q.light = Quads.FULL_BRIGHT;
        q.color = sending ? 0xFFFFFFFF : 0xFF566674;
        q.box(0.38, 1.18, 0.38, 0.62, h - 0.35, 0.62, sending ? Quads.CYAN : Quads.OFF);

        // Crown: flanged collar, 4 copper emitter pods with steel prongs, pulsing plasma emitter orb
        q.light = save;
        q.color = color;
        q.box(-0.08, h - 0.35, -0.08, 1.08, h - 0.16, 1.08, Quads.TRIM);
        q.box(0.0, h - 0.16, 0.0, 1.0, h - 0.02, 1.0, Quads.BAND);
        for (int i = 0; i < 4; i++) {
            double ox = i % 2 == 0 ? -0.18 : 0.74;
            double oz = i < 2 ? -0.18 : 0.74;
            q.box(ox, h - 0.02, oz, ox + 0.44, h + 0.48, oz + 0.44, Quads.COIL_H);
            q.box(ox - 0.02, h + 0.48, oz - 0.02, ox + 0.46, h + 0.58, oz + 0.46, Quads.TRIM);
            q.box(ox + 0.14, h + 0.58, oz + 0.14, ox + 0.30, h + 0.94, oz + 0.30, Quads.STEEL);
            q.light = Quads.FULL_BRIGHT;
            q.box(ox + 0.16, h + 0.94, oz + 0.16, ox + 0.28, h + 1.10, oz + 0.28, sending ? Quads.CYAN : Quads.OFF);
            q.light = save;
        }
        if (!sending) {
            q.light = Quads.FULL_BRIGHT;
            q.color = 0xFF6A7A86;
            q.box(0.32, h - 0.02, 0.32, 0.68, h + 0.52, 0.68, Quads.OFF);
        }
        q.light = save;
        q.color = color;
    }

    private static void pulsingOrb(Quads q, int blocks, float time) {
        double h = blocks;
        int save = q.light;
        int color = q.color;
        q.light = Quads.FULL_BRIGHT;
        q.color = 0xFFFFFFFF;
        double pulse = 0.045 * Math.sin(time * 0.6);
        q.box(0.32 - pulse, h - 0.02, 0.32 - pulse, 0.68 + pulse, h + 0.52 + pulse, 0.68 + pulse, Quads.CYAN);
        q.light = save;
        q.color = color;
    }

    // no @Override: only NeoForge has this on the renderer
    public net.minecraft.world.phys.AABB getRenderBoundingBox(PylonBlockEntity pylon) {
        return pylon.getRenderBoundingBox();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return !StructureRenderer.sectionBaked;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
