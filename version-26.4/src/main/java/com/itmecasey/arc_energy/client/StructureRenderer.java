package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws a formed reactor or capacitor from a cached {@link Quads.BakedMesh} (baked into chunk sections when enabled). */
public final class StructureRenderer implements BlockEntityRenderer<ControllerBlockEntity, StructureRenderer.State> {
    static final Identifier ATLAS = Identifier.fromNamespaceAndPath(ModContent.MODID, "textures/entity/structure.png");
    static final Identifier CAPACITOR_ATLAS = Identifier.fromNamespaceAndPath(ModContent.MODID, "textures/entity/capacitor.png");
    static final Identifier SUBSTATION_ATLAS = Identifier.fromNamespaceAndPath(ModContent.MODID, "textures/entity/substation.png");
    public static final Identifier BLOCK_ATLAS_SPRITE = Identifier.fromNamespaceAndPath(ModContent.MODID, "block/structure_atlas");
    public static final Identifier CAPACITOR_ATLAS_SPRITE = Identifier.fromNamespaceAndPath(ModContent.MODID, "block/capacitor_atlas");
    public static final Identifier SUBSTATION_ATLAS_SPRITE = Identifier.fromNamespaceAndPath(ModContent.MODID, "block/substation_atlas");
    private static final boolean LOG_MESH = System.getenv("ARC_ENERGY_TOUR") != null;

    /** Set true by the NeoForge client entrypoint to bake static geometry into chunk sections. */
    public static volatile boolean sectionBaked;

    public record BakedPair(Quads.BakedMesh solid, Quads.BakedMesh glass, int minX, int minY, int minZ, int w, int h, int d,
                            Kind kind) {
    }

    private record Cached(Quads.BakedMesh solid, Quads.BakedMesh glass, int structureVersion,
                          int minX, int minY, int minZ, int w, int h, int d,
                          Kind kind, boolean running, boolean overheated, int chargeLevel) {
        boolean matches(int structureVersion, int minX, int minY, int minZ, int w, int h, int d,
                        Kind kind, boolean running, boolean overheated, int chargeLevel) {
            return this.structureVersion == structureVersion && this.minX == minX && this.minY == minY && this.minZ == minZ
                    && this.w == w && this.h == h && this.d == d
                    && this.kind == kind && this.running == running
                    && this.overheated == overheated && this.chargeLevel == chargeLevel;
        }
    }

    private static final WeakHashMap<ControllerBlockEntity, Cached> CACHE = new WeakHashMap<>();
    /** Last CPU submit duration in nanoseconds (used by the dev FPS probe). */
    public static volatile long lastSubmitNanos;

    public static synchronized BakedPair getOrBake(ControllerBlockEntity controller) {
        if (!controller.formed() || controller.getLevel() == null) {
            CACHE.remove(controller);
            return null;
        }
        BlockPos min = controller.min();
        BlockPos max = controller.max();
        int minX = min.getX();
        int minY = min.getY();
        int minZ = min.getZ();
        int w = max.getX() - minX + 1;
        int h = max.getY() - minY + 1;
        int d = max.getZ() - minZ + 1;
        int structureVersion = controller.structureVersion();
        Kind kind = controller.kind;
        boolean running = controller.running();
        boolean overheated = controller.status() == ControllerBlockEntity.OVERHEATED;
        int chargeLevel = kind == Kind.CAPACITOR ? controller.chargeLevel() : 0;

        Cached cached = CACHE.get(controller);
        if (cached == null || !cached.matches(structureVersion, minX, minY, minZ, w, h, d, kind, running, overheated, chargeLevel)) {
            StructureDraw.Shape shape = new StructureDraw.Shape(w, h, d, controller.kinds(), controller.windows(),
                    kind, running, overheated, chargeLevel, 0, 0, 0);
            Quads solidRec = new Quads(false);
            StructureDraw.draw(solidRec, shape, 0f);
            Quads.BakedMesh solidMesh = solidRec.finish();

            Quads glassRec = new Quads(true);
            StructureDraw.draw(glassRec, shape, 0f);
            Quads.BakedMesh glassMesh = glassRec.finish();

            cached = new Cached(solidMesh, glassMesh, structureVersion, minX, minY, minZ, w, h, d, kind, running, overheated, chargeLevel);
            CACHE.put(controller, cached);
            if (LOG_MESH) {
                System.out.println("ARC-ENERGY-MESH " + w + "x" + h + "x" + d
                        + " kind=" + kind + " run=" + running + " charge=" + chargeLevel
                        + " solidQuads=" + solidMesh.quads + " glassQuads=" + glassMesh.quads);
            }
        }
        return new BakedPair(cached.solid, cached.glass, cached.minX, cached.minY, cached.minZ, cached.w, cached.h, cached.d, cached.kind);
    }

    public static final class State extends BlockEntityRenderState {
        Quads.BakedMesh solid;
        Quads.BakedMesh glass;
        Kind kind = Kind.REACTOR;
        BlockPos origin = BlockPos.ZERO;
        java.util.List<com.itmecasey.arc_energy.Blueprint.GhostCell> ghosts;
        BlockPos ghostOrigin = BlockPos.ZERO;
        boolean repairMode;
        long ghostTime;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ControllerBlockEntity controller, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(controller, state, breakProgress);
        state.solid = null;
        state.glass = null;
        state.ghosts = null;
        if (!controller.formed()) {
            GhostRenderer.extract(controller, state);
        }
        StructureArcs.track(controller);
        if (sectionBaked) {
            StructureSections.syncController(controller);
            return;
        }
        BakedPair baked = getOrBake(controller);
        if (baked == null) {
            return;
        }
        BlockPos min = controller.min();
        state.origin = min.subtract(controller.getBlockPos());
        state.solid = baked.solid();
        state.glass = baked.glass();
        state.kind = baked.kind();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.ghosts != null && !state.ghosts.isEmpty()) {
            GhostRenderer.submit(state, poseStack, collector);
        }
        if (sectionBaked) {
            lastSubmitNanos = 0L;
            return;
        }
        if (state.solid == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(state.origin.getX(), state.origin.getY(), state.origin.getZ());
        Identifier atlas = switch (state.kind) {
            case CAPACITOR -> CAPACITOR_ATLAS;
            case SUBSTATION -> SUBSTATION_ATLAS;
            default -> ATLAS;
        };
        RenderType solid = RenderTypes.entityCutoutCull(atlas);
        Quads.BakedMesh solidMesh = state.solid;
        collector.submitCustomGeometry(poseStack, solid, (pose, buffer) -> {
            long start = System.nanoTime();
            solidMesh.emit(pose, buffer, state.lightCoords);
            lastSubmitNanos = System.nanoTime() - start;
        });
        Quads.BakedMesh glassMesh = state.glass;
        if (glassMesh != null && glassMesh.quads > 0) {
            RenderType glass = RenderTypes.entityTranslucentCull(atlas);
            collector.submitCustomGeometry(poseStack, glass, (pose, buffer) -> {
                long start = System.nanoTime();
                glassMesh.emit(pose, buffer, state.lightCoords);
                lastSubmitNanos += System.nanoTime() - start;
            });
        }
        poseStack.popPose();
    }

    // no @Override: only NeoForge has this on the renderer
    public net.minecraft.world.phys.AABB getRenderBoundingBox(ControllerBlockEntity controller) {
        return controller.getRenderBoundingBox();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return false;
    }

    @Override
    public int getViewDistance() {
        return 320;
    }
}
