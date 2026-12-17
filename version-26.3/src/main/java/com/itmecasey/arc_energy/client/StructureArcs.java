package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.client.ArcEffectsClient;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The lightning inside a running reactor or capacitor, played with Arc Effects: it is an effect, not part of the machine. */
final class StructureArcs {
    private static final int ARCS = 4;

    private static final class Set {
        final UUID[] ids = new UUID[ARCS];
        long beat = -1;
        boolean shown;

        Set() {
            for (int i = 0; i < ARCS; i++) {
                ids[i] = UUID.randomUUID();
            }
        }
    }

    private static final Map<ControllerBlockEntity, Set> SETS = new IdentityHashMap<>();

    private StructureArcs() {
    }

    static void track(ControllerBlockEntity controller, boolean capacitor) {
        Set set = SETS.computeIfAbsent(controller, c -> new Set());
        if (!controller.formed() || !controller.running() || controller.getLevel() == null) {
            hide(set);
            return;
        }
        long beat = controller.getLevel().getGameTime() / 6;
        if (beat == set.beat) {
            return;
        }
        set.beat = beat;
        BlockPos min = controller.min();
        BlockPos max = controller.max();
        double w = max.getX() - min.getX() + 1;
        double h = max.getY() - min.getY() + 1;
        double d = max.getZ() - min.getZ() + 1;
        Random random = new Random(beat * 7919L + min.asLong());
        int body = capacitor ? 0xB46BFF : 0x28D8FF;
        for (int i = 0; i < ARCS; i++) {
            double y = min.getY() + 1.5 + random.nextDouble() * Math.max(0.5, h - 3.5);
            Vec3 from = new Vec3(min.getX() + w / 2 + (random.nextDouble() - 0.5) * 0.6, y, min.getZ() + d / 2 + (random.nextDouble() - 0.5) * 0.6);
            boolean alongX = random.nextBoolean();
            double toX = alongX ? (random.nextBoolean() ? min.getX() + 1.4 : max.getX() - 0.4) : min.getX() + 1.4 + random.nextDouble() * Math.max(0.1, w - 2.8);
            double toZ = alongX ? min.getZ() + 1.4 + random.nextDouble() * Math.max(0.1, d - 2.8) : (random.nextBoolean() ? min.getZ() + 1.4 : max.getZ() - 0.4);
            Vec3 to = new Vec3(toX, y + (random.nextDouble() - 0.5) * 1.6, toZ);
            ArcEffectsClient.show(set.ids[i], ArcEffects.beam("chain", "lightning").color(body).colors(capacitor ? 0x4B1F8A : 0x0B4FD0, body, 0xF2FBFF)
                    .arcColors(body, 0xF2FBFF).width(0.5f).light(5).from(Anchor.at(from)).to(Anchor.at(to)).life(0).silent());
        }
        set.shown = true;
    }

    private static void hide(Set set) {
        if (set.shown) {
            for (UUID id : set.ids) {
                ArcEffectsClient.hide(id);
            }
            set.shown = false;
            set.beat = -1;
        }
    }

    static void tick(Minecraft mc) {
        SETS.entrySet().removeIf(entry -> {
            ControllerBlockEntity c = entry.getKey();
            boolean gone = c.isRemoved() || c.getLevel() != mc.level;
            if (gone) {
                hide(entry.getValue());
            }
            return gone;
        });
    }
}
