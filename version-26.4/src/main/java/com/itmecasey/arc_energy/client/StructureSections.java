package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;

/**
 * Tracks formed multiblocks and pylons whose static meshes are baked into chunk sections,
 * marking only the affected section ranges dirty when their shape or visual state changes.
 */
public final class StructureSections {
    private record CtrlSig(boolean formed, BlockPos min, BlockPos max, int structureVersion,
                           Kind kind, boolean running, boolean overheated, int chargeLevel) {
        static CtrlSig of(ControllerBlockEntity c) {
            boolean formed = c.formed();
            Kind kind = c.kind;
            return new CtrlSig(
                    formed,
                    formed ? c.min() : null,
                    formed ? c.max() : null,
                    c.structureVersion(),
                    kind,
                    c.running(),
                    c.status() == ControllerBlockEntity.OVERHEATED,
                    kind == Kind.CAPACITOR ? c.chargeLevel() : 0);
        }
    }

    private record PylonSig(int masts, boolean sending, BlockPos pos) {
        static PylonSig of(PylonBlockEntity p) {
            return new PylonSig(p.masts(), p.active() != 0, p.getBlockPos());
        }
    }

    private static final Map<ControllerBlockEntity, CtrlSig> CONTROLLERS = new IdentityHashMap<>();
    private static final Map<PylonBlockEntity, PylonSig> PYLONS = new IdentityHashMap<>();

    private StructureSections() {
    }

    public static Collection<ControllerBlockEntity> trackedControllers() {
        return CONTROLLERS.keySet();
    }

    public static Collection<PylonBlockEntity> trackedPylons() {
        return PYLONS.keySet();
    }

    /** Records a controller's current signature from chunk-section compilation without re-dirtying. */
    public static void recordBakedController(ControllerBlockEntity controller) {
        CONTROLLERS.put(controller, CtrlSig.of(controller));
    }

    /** Records a pylon's current signature from chunk-section compilation without re-dirtying. */
    public static void recordBakedPylon(PylonBlockEntity pylon) {
        PYLONS.put(pylon, PylonSig.of(pylon));
    }

    public static void syncController(ControllerBlockEntity controller) {
        Level level = controller.getLevel();
        if (!(level instanceof ClientLevel clientLevel)) {
            return;
        }
        CtrlSig next = CtrlSig.of(controller);
        CtrlSig prev = CONTROLLERS.put(controller, next);
        if (next.equals(prev)) {
            return;
        }
        if (prev != null) {
            dirtyController(clientLevel, prev);
        }
        dirtyController(clientLevel, next);
    }

    public static void syncPylon(PylonBlockEntity pylon) {
        Level level = pylon.getLevel();
        if (!(level instanceof ClientLevel clientLevel)) {
            return;
        }
        PylonSig next = PylonSig.of(pylon);
        PylonSig prev = PYLONS.put(pylon, next);
        if (next.equals(prev)) {
            return;
        }
        int maxMasts = Math.max(prev != null ? prev.masts() : 0, next.masts());
        if (maxMasts > 0 || (prev != null && prev.masts() > 0)) {
            dirtyPylon(clientLevel, next.pos(), maxMasts);
        }
    }

    static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            CONTROLLERS.clear();
            PYLONS.clear();
            return;
        }
        Iterator<Map.Entry<ControllerBlockEntity, CtrlSig>> cit = CONTROLLERS.entrySet().iterator();
        while (cit.hasNext()) {
            Map.Entry<ControllerBlockEntity, CtrlSig> entry = cit.next();
            ControllerBlockEntity c = entry.getKey();
            CtrlSig prev = entry.getValue();
            if (c.isRemoved() || c.getLevel() != level) {
                cit.remove();
                if (c.getLevel() == level || c.isRemoved()) {
                    dirtyController(level, prev);
                }
                continue;
            }
            CtrlSig next = CtrlSig.of(c);
            if (!next.equals(prev)) {
                entry.setValue(next);
                dirtyController(level, prev);
                dirtyController(level, next);
            }
        }
        Iterator<Map.Entry<PylonBlockEntity, PylonSig>> pit = PYLONS.entrySet().iterator();
        while (pit.hasNext()) {
            Map.Entry<PylonBlockEntity, PylonSig> entry = pit.next();
            PylonBlockEntity p = entry.getKey();
            PylonSig prev = entry.getValue();
            if (p.isRemoved() || p.getLevel() != level) {
                pit.remove();
                if (prev.masts() > 0 && (p.getLevel() == level || p.isRemoved())) {
                    dirtyPylon(level, prev.pos(), prev.masts());
                }
                continue;
            }
            PylonSig next = PylonSig.of(p);
            if (!next.equals(prev)) {
                entry.setValue(next);
                dirtyPylon(level, prev.pos(), Math.max(prev.masts(), next.masts()));
            }
        }
    }

    private static void dirtyController(ClientLevel level, CtrlSig sig) {
        if (!sig.formed() || sig.min() == null || sig.max() == null) {
            return;
        }
        BlockPos min = sig.min();
        BlockPos max = sig.max();
        int extraY = (sig.kind() == Kind.CAPACITOR || sig.kind() == Kind.SUBSTATION) ? 2 : 1;
        level.setSectionRangeDirty(
                SectionPos.blockToSectionCoord(min.getX()),
                SectionPos.blockToSectionCoord(min.getY()),
                SectionPos.blockToSectionCoord(min.getZ()),
                SectionPos.blockToSectionCoord(max.getX()),
                SectionPos.blockToSectionCoord(max.getY() + extraY),
                SectionPos.blockToSectionCoord(max.getZ()));
    }

    private static void dirtyPylon(ClientLevel level, BlockPos pos, int masts) {
        int sx = SectionPos.blockToSectionCoord(pos.getX());
        int sz = SectionPos.blockToSectionCoord(pos.getZ());
        level.setSectionRangeDirty(
                sx,
                SectionPos.blockToSectionCoord(pos.getY()),
                sz,
                sx,
                SectionPos.blockToSectionCoord(pos.getY() + masts + 3),
                sz);
    }
}
