package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Draws a formed reactor, capacitor, or substation from a cached {@link Quads.BakedMesh}. */
public final class StructureRenderer implements BlockEntityRenderer<ControllerBlockEntity> {
    static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(ModContent.MODID, "textures/entity/structure.png");
    static final ResourceLocation CAPACITOR_ATLAS = ResourceLocation.fromNamespaceAndPath(ModContent.MODID, "textures/entity/capacitor.png");
    static final ResourceLocation SUBSTATION_ATLAS = ResourceLocation.fromNamespaceAndPath(ModContent.MODID, "textures/entity/substation.png");
    public static final ResourceLocation BLOCK_ATLAS_SPRITE = ResourceLocation.fromNamespaceAndPath(ModContent.MODID, "block/structure_atlas");
    public static final ResourceLocation CAPACITOR_ATLAS_SPRITE = ResourceLocation.fromNamespaceAndPath(ModContent.MODID, "block/capacitor_atlas");
    public static final ResourceLocation SUBSTATION_ATLAS_SPRITE = ResourceLocation.fromNamespaceAndPath(ModContent.MODID, "block/substation_atlas");

    public static volatile boolean sectionBaked;
    public static volatile long lastSubmitNanos;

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
        }
        return new BakedPair(cached.solid, cached.glass, cached.minX, cached.minY, cached.minZ, cached.w, cached.h, cached.d, cached.kind);
    }

    @Override
    public void render(ControllerBlockEntity controller, float partialTicks, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (!controller.formed()) {
            GhostRenderer.render(controller, poseStack, bufferSource);
        }
        StructureArcs.track(controller);
        BakedPair baked = getOrBake(controller);
        if (baked == null) {
            return;
        }
        BlockPos origin = controller.min().subtract(controller.getBlockPos());
        poseStack.pushPose();
        poseStack.translate(origin.getX(), origin.getY(), origin.getZ());
        ResourceLocation atlas = switch (baked.kind()) {
            case CAPACITOR -> CAPACITOR_ATLAS;
            case SUBSTATION -> SUBSTATION_ATLAS;
            default -> ATLAS;
        };
        long start = System.nanoTime();
        VertexConsumer solidBuf = bufferSource.getBuffer(RenderType.entityCutoutNoCull(atlas));
        baked.solid().emit(poseStack.last(), solidBuf, packedLight);
        Quads.BakedMesh glassMesh = baked.glass();
        if (glassMesh != null && glassMesh.quads > 0) {
            VertexConsumer glassBuf = bufferSource.getBuffer(RenderType.entityTranslucent(atlas));
            glassMesh.emit(poseStack.last(), glassBuf, packedLight);
        }
        lastSubmitNanos = System.nanoTime() - start;
        poseStack.popPose();
    }

    // no @Override: only NeoForge/Forge have this on the renderer
    public net.minecraft.world.phys.AABB getRenderBoundingBox(ControllerBlockEntity controller) {
        return controller.getRenderBoundingBox();
    }

    @Override
    public boolean shouldRenderOffScreen(ControllerBlockEntity controller) {
        return false;
    }

    @Override
    public int getViewDistance() {
        return 320;
    }
}
