package com.itmecasey.arc_energy.neoforge;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.client.PylonRenderer;
import com.itmecasey.arc_energy.client.Quads;
import com.itmecasey.arc_energy.client.StructureRenderer;
import com.itmecasey.arc_energy.client.StructureSections;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Bakes formed multiblock and static pylon meshes into Minecraft 26.3 chunk sections via
 * NeoForge's {@link AddSectionGeometryEvent} so they draw through {@code multidrawindirect}
 * with zero per-frame CPU submission.
 */
public final class NeoForgeSections {
    public static final java.util.concurrent.atomic.AtomicInteger sectionBuilds = new java.util.concurrent.atomic.AtomicInteger();

    private record BakedItem(
            Quads.BakedMesh solid,
            Quads.BakedMesh glass,
            int originX, int originY, int originZ,
            double clampMaxX, double clampMaxY, double clampMaxZ,
            boolean filterToSection,
            Kind kind) {
    }

    private NeoForgeSections() {
    }

    static void install() {
        StructureRenderer.sectionBaked = true;
        // core-bypass: AddSectionGeometryEvent is a NeoForge chunk-section mesh hook not in Barely Core
        NeoForge.EVENT_BUS.addListener(AddSectionGeometryEvent.class, NeoForgeSections::onAddSectionGeometry);
    }

    private static void onAddSectionGeometry(AddSectionGeometryEvent event) {
        BlockPos secOrigin = event.getSectionOrigin();
        int secX = secOrigin.getX();
        int secY = secOrigin.getY();
        int secZ = secOrigin.getZ();
        int sx = secX >> 4;
        int sy = secY >> 4;
        int sz = secZ >> 4;
        Level level = event.getLevel();

        List<ControllerBlockEntity> seenControllers = null;
        List<BakedItem> items = null;

        for (int cx = sx - 1; cx <= sx + 1; cx++) {
            for (int cz = sz - 1; cz <= sz + 1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof ControllerBlockEntity controller) {
                        if (seenControllers == null) {
                            seenControllers = new ArrayList<>(4);
                        }
                        if (!containsIdentity(seenControllers, controller)) {
                            seenControllers.add(controller);
                            BakedItem item = tryBakeController(controller, secX, secY, secZ, sx, sy, sz);
                            if (item != null) {
                                if (items == null) {
                                    items = new ArrayList<>(4);
                                }
                                items.add(item);
                            }
                        }
                    } else if (be instanceof PylonBlockEntity pylon) {
                        BakedItem item = tryBakePylon(pylon, secY, sx, sz);
                        if (item != null) {
                            if (items == null) {
                                items = new ArrayList<>(4);
                            }
                            items.add(item);
                        }
                    }
                }
            }
        }

        // Also include any already-tracked oversized multiblocks spanning beyond a 1-chunk radius.
        for (ControllerBlockEntity controller : StructureSections.trackedControllers()) {
            if (controller.isRemoved() || controller.getLevel() != level) {
                continue;
            }
            if (seenControllers != null && containsIdentity(seenControllers, controller)) {
                continue;
            }
            BakedItem item = tryBakeController(controller, secX, secY, secZ, sx, sy, sz);
            if (item != null) {
                if (items == null) {
                    items = new ArrayList<>(4);
                }
                items.add(item);
            }
        }

        if (items == null) {
            return;
        }

        var blockAtlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        TextureAtlasSprite structureSprite = blockAtlas.getSprite(StructureRenderer.BLOCK_ATLAS_SPRITE);
        float su0 = structureSprite.getU0();
        float sv0 = structureSprite.getV0();
        float suSpan = structureSprite.getU1() - su0;
        float svSpan = structureSprite.getV1() - sv0;

        boolean hasCapacitor = false;
        boolean hasSubstation = false;
        for (int i = 0; i < items.size(); i++) {
            Kind k = items.get(i).kind();
            if (k == Kind.CAPACITOR) {
                hasCapacitor = true;
            } else if (k == Kind.SUBSTATION) {
                hasSubstation = true;
            }
        }
        float cu0 = su0, cv0 = sv0, cuSpan = suSpan, cvSpan = svSpan;
        if (hasCapacitor) {
            TextureAtlasSprite capSprite = blockAtlas.getSprite(StructureRenderer.CAPACITOR_ATLAS_SPRITE);
            cu0 = capSprite.getU0();
            cv0 = capSprite.getV0();
            cuSpan = capSprite.getU1() - cu0;
            cvSpan = capSprite.getV1() - cv0;
        }
        float xu0 = su0, xv0 = sv0, xuSpan = suSpan, xvSpan = svSpan;
        if (hasSubstation) {
            TextureAtlasSprite subSprite = blockAtlas.getSprite(StructureRenderer.SUBSTATION_ATLAS_SPRITE);
            xu0 = subSprite.getU0();
            xv0 = subSprite.getV0();
            xuSpan = subSprite.getU1() - xu0;
            xvSpan = subSprite.getV1() - xv0;
        }
        final float fSu0 = su0, fSv0 = sv0, fSuSpan = suSpan, fSvSpan = svSpan;
        final float fCu0 = cu0, fCv0 = cv0, fCuSpan = cuSpan, fCvSpan = cvSpan;
        final float fXu0 = xu0, fXv0 = xv0, fXuSpan = xuSpan, fXvSpan = xvSpan;
        List<BakedItem> snapshot = items;

        sectionBuilds.incrementAndGet();
        event.addRenderer(context -> {
            VertexConsumer cutout = null;
            VertexConsumer translucent = null;
            var region = context.getRegion();
            for (int i = 0; i < snapshot.size(); i++) {
                BakedItem item = snapshot.get(i);
                float u0, v0, uSpan, vSpan;
                switch (item.kind()) {
                    case CAPACITOR -> { u0 = fCu0; v0 = fCv0; uSpan = fCuSpan; vSpan = fCvSpan; }
                    case SUBSTATION -> { u0 = fXu0; v0 = fXv0; uSpan = fXuSpan; vSpan = fXvSpan; }
                    default -> { u0 = fSu0; v0 = fSv0; uSpan = fSuSpan; vSpan = fSvSpan; }
                }
                if (item.solid() != null && item.solid().quads > 0) {
                    if (cutout == null) {
                        cutout = context.getOrCreateChunkBuffer(ChunkSectionLayer.CUTOUT);
                    }
                    item.solid().emitSection(
                            cutout, region,
                            item.originX(), item.originY(), item.originZ(),
                            secX, secY, secZ,
                            item.clampMaxX(), item.clampMaxY(), item.clampMaxZ(),
                            u0, v0, uSpan, vSpan,
                            item.filterToSection());
                }
                if (item.glass() != null && item.glass().quads > 0) {
                    if (translucent == null) {
                        translucent = context.getOrCreateChunkBuffer(ChunkSectionLayer.TRANSLUCENT);
                    }
                    item.glass().emitSection(
                            translucent, region,
                            item.originX(), item.originY(), item.originZ(),
                            secX, secY, secZ,
                            item.clampMaxX(), item.clampMaxY(), item.clampMaxZ(),
                            u0, v0, uSpan, vSpan,
                            item.filterToSection());
                }
            }
        });
    }

    private static BakedItem tryBakeController(ControllerBlockEntity controller, int secX, int secY, int secZ, int sx, int sy, int sz) {
        if (!controller.formed()) {
            return null;
        }
        Kind kind = controller.kind;
        int extraY = (kind == Kind.CAPACITOR || kind == Kind.SUBSTATION) ? 2 : 1;
        BlockPos min = controller.min();
        BlockPos max = controller.max();
        int minX = min.getX();
        int minY = min.getY();
        int minZ = min.getZ();
        int maxX = max.getX();
        int maxY = max.getY();
        int maxZ = max.getZ();
        if (minX > secX + 15 || maxX < secX || minY > secY + 15 || maxY + extraY < secY || minZ > secZ + 15 || maxZ < secZ) {
            return null;
        }
        StructureSections.recordBakedController(controller);
        StructureRenderer.BakedPair pair = StructureRenderer.getOrBake(controller);
        if (pair == null) {
            return null;
        }
        boolean singleSection = (pair.minX() >> 4) == sx && ((pair.minX() + pair.w() - 1) >> 4) == sx
                && (pair.minY() >> 4) == sy && ((pair.minY() + pair.h() + extraY) >> 4) == sy
                && (pair.minZ() >> 4) == sz && ((pair.minZ() + pair.d() - 1) >> 4) == sz;
        return new BakedItem(
                pair.solid(),
                pair.glass(),
                pair.minX(), pair.minY(), pair.minZ(),
                pair.w(), pair.h() + extraY + 0.5, pair.d(),
                !singleSection,
                pair.kind());
    }

    private static BakedItem tryBakePylon(PylonBlockEntity pylon, int secY, int sx, int sz) {
        int masts = pylon.masts();
        if (masts <= 0) {
            return null;
        }
        BlockPos p = pylon.getBlockPos();
        if ((p.getX() >> 4) != sx || (p.getZ() >> 4) != sz || p.getY() > secY + 15 || p.getY() + masts + 3 < secY) {
            return null;
        }
        StructureSections.recordBakedPylon(pylon);
        Quads.BakedMesh mesh = PylonRenderer.getOrBake(masts, pylon.active() != 0);
        return new BakedItem(
                mesh,
                null,
                p.getX(), p.getY(), p.getZ(),
                1.0, masts + 3.0, 1.0,
                true,
                Kind.REACTOR);
    }

    private static <T> boolean containsIdentity(List<T> list, T target) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == target) {
                return true;
            }
        }
        return false;
    }
}
