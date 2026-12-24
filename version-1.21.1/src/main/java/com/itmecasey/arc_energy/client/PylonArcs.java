package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Config;
import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.client.ArcEffectsClient;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** The lightning between a pylon's crown and each block it links to (crown-to-crown for pylons, crown-to-arrester for substations). */
public final class PylonArcs {
    public static volatile boolean enabled = true;

    private record Arc(UUID id, PylonBlockEntity pylon, int index, String look) {
    }

    private static final Map<String, Arc> SHOWN = new HashMap<>();
    private static final Map<PylonBlockEntity, Boolean> SEEN = new java.util.IdentityHashMap<>();
    private static final DustParticleOptions LINK_DUST = new DustParticleOptions(new org.joml.Vector3f(0.157f, 0.847f, 1.0f), 0.9f);

    private PylonArcs() {
    }

    public static void clearAll() {
        for (Arc arc : SHOWN.values()) {
            ArcEffectsClient.hide(arc.id);
        }
        SHOWN.clear();
    }

    static void track(PylonBlockEntity pylon) {
        if (!enabled) {
            return;
        }
        SEEN.put(pylon, Boolean.TRUE);
        if (Config.reducedEffects()) {
            for (int i = 0; i < pylon.links().size(); i++) {
                String key = pylon.getBlockPos().asLong() + ":" + i;
                Arc shown = SHOWN.remove(key);
                if (shown != null) {
                    ArcEffectsClient.hide(shown.id);
                }
            }
            return;
        }
        for (int i = 0; i < pylon.links().size(); i++) {
            update(pylon, i);
        }
    }

    private static Vec3 emitter(PylonBlockEntity pylon) {
        // Crown block is at base + masts + 1; the crown emitter orb center in PylonRenderer is h + 0.25 = crownY + 1.25.
        return Vec3.atCenterOf(pylon.crown()).add(0, 0.75, 0);
    }

    private static Vec3 targetPoint(PylonBlockEntity pylon, BlockPos target) {
        if (pylon.getLevel() != null) {
            var be = pylon.getLevel().getBlockEntity(target);
            if (be instanceof PylonBlockEntity other && other.masts() > 0) {
                return emitter(other);
            }
            if (be instanceof ControllerBlockEntity sub && sub.kind == Kind.SUBSTATION && sub.formed()) {
                return sub.receiverPoint();
            }
        }
        return Vec3.atCenterOf(target);
    }

    private static void update(PylonBlockEntity pylon, int index) {
        String key = pylon.getBlockPos().asLong() + ":" + index;
        boolean on = (pylon.active() >> index & 1) != 0 && pylon.masts() > 0;
        BlockPos target = pylon.links().get(index);
        int extra = -1;
        if (pylon.getLevel() != null) {
            var be = pylon.getLevel().getBlockEntity(target);
            if (be instanceof PylonBlockEntity other && other.masts() > 0) {
                extra = other.masts();
            } else if (be instanceof ControllerBlockEntity sub && sub.kind == Kind.SUBSTATION && sub.formed()) {
                extra = 1000 + sub.structureVersion();
            }
        }
        Vec3 to = targetPoint(pylon, target);
        String look = on + ":" + target.asLong() + ":" + pylon.masts() + ":" + extra;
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
        Vec3 from = emitter(pylon);
        ArcEffectsClient.show(id, ArcEffects.beam("chain", "lightning").color(0x28D8FF).colors(0x0B4FD0, 0x28C8FF, 0xD8F6FF)
                .arcColors(0x1878FF, 0xD8F6FF).width(1.8f).light(0).from(Anchor.at(from)).to(Anchor.at(to)).life(0).silent());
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
        if (!enabled || mc.level == null || !Config.reducedEffects() || mc.level.getGameTime() % 2 != 0) {
            return;
        }
        for (PylonBlockEntity pylon : SEEN.keySet()) {
            if (pylon.masts() == 0) {
                continue;
            }
            Vec3 from = emitter(pylon);
            for (int i = 0; i < pylon.links().size(); i++) {
                if ((pylon.active() >> i & 1) == 0) {
                    continue;
                }
                Vec3 to = targetPoint(pylon, pylon.links().get(i));
                double dist = from.distanceTo(to);
                int steps = Math.max(2, Math.min(20, (int) Math.ceil(dist / 2.5)));
                for (int s = 1; s < steps; s++) {
                    double t = (double) s / steps;
                    Vec3 pt = from.lerp(to, t);
                    mc.level.addParticle(LINK_DUST, pt.x, pt.y, pt.z, 0, 0.005, 0);
                }
                mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 0, 0.02, 0);
            }
        }
    }
}
