package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.client.ArcEffectsClient;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The lightning between a pylon's crown and each block it feeds, drawn with Arc Effects while power goes down that link. */
final class PylonArcs {
    private record Arc(UUID id, PylonBlockEntity pylon, int index, String look) {
    }

    private static final Map<String, Arc> SHOWN = new HashMap<>();
    private static final Map<PylonBlockEntity, Boolean> SEEN = new java.util.IdentityHashMap<>();

    private PylonArcs() {
    }

    static void track(PylonBlockEntity pylon) {
        SEEN.put(pylon, Boolean.TRUE);
        for (int i = 0; i < pylon.links().size(); i++) {
            update(pylon, i);
        }
    }

    private static void update(PylonBlockEntity pylon, int index) {
        String key = pylon.getBlockPos().asLong() + ":" + index;
        boolean on = (pylon.active() >> index & 1) != 0 && pylon.masts() > 0;
        BlockPos target = pylon.links().get(index);
        String look = on + ":" + target.asLong() + ":" + pylon.masts();
        Arc shown = SHOWN.get(key);
        if (shown != null && shown.look.equals(look)) {
            return;
        }
        UUID id = shown != null ? shown.id : UUID.randomUUID();
        if (!on) {
            if (shown != null) {
                ArcEffectsClient.hide(id);
                SHOWN.remove(key);
            }
            return;
        }
        Vec3 from = Vec3.atCenterOf(pylon.crown()).add(0, 0.45, 0);
        Vec3 to = Vec3.atCenterOf(target);
        ArcEffectsClient.show(id, ArcEffects.beam("chain", "lightning").color(0x28D8FF).colors(0x0B4FD0, 0x28C8FF, 0xD8F6FF)
                .arcColors(0x1878FF, 0xD8F6FF).width(1.8f).light(8).from(Anchor.at(from)).to(Anchor.at(to)).life(0).silent());
        SHOWN.put(key, new Arc(id, pylon, index, look));
    }

    static void tick(Minecraft mc) {
        SEEN.keySet().removeIf(p -> p.isRemoved() || p.getLevel() != mc.level);
        SHOWN.values().removeIf(arc -> {
            boolean gone = arc.pylon.isRemoved() || arc.pylon.getLevel() != mc.level || arc.index >= arc.pylon.links().size();
            if (gone) {
                ArcEffectsClient.hide(arc.id);
            }
            return gone;
        });
    }
}
