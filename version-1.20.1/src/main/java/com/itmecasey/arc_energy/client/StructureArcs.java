package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Config;
import com.itmecasey.arc_energy.Kind;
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
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/**
 * Ambient Arc Effects inside formed multiblocks:
 * - Reactor: 4 crisp {@code chain/lightning} arcs between core and walls.
 * - Capacitor Matrix: I/O-reactive {@code bezier/plasma} flux ribbons, rising {@code bezier/motes},
 *   and a roof {@code helix/laser} crown aura at high charge.
 * - Substation: electric-teal/amber {@code chain/lightning} arcs around the roof ceramic arrester.
 *
 * When {@link Config#reducedEffects()} is enabled, replaces full beams with a single stationary
 * glow anchor plus lightweight vanilla particles.
 */
public final class StructureArcs {
    public static volatile boolean enableReactor = true;
    public static volatile boolean enableCapacitor = true;
    public static volatile boolean enableSubstation = true;
    /** Bit 0 = motes, bit 1 = plasma ribbons, bit 2 = high-charge roof spire aura. */
    public static volatile int capMask = 0x7;
    /** When {@code >= 0}, overrides every effect's light radius for benchmarking; {@code -1} uses native lights. */
    public static volatile float testLight = -1f;

    private static final int REACTOR_ARCS = 4;
    private static final int SUBSTATION_ARCS = 2;
    private static final int MAX_EFFECTS = 6;

    private static final class Set {
        final UUID[] ids = new UUID[MAX_EFFECTS];
        long beat = -1;
        int lastFlow = -1;
        boolean lastHighCharge;
        boolean lastReduced;
        boolean shown;

        Set() {
            for (int i = 0; i < MAX_EFFECTS; i++) {
                ids[i] = UUID.randomUUID();
            }
        }
    }

    private static final Map<ControllerBlockEntity, Set> SETS = new IdentityHashMap<>();
    private static final Random PARTICLE_RNG = new Random();

    private StructureArcs() {
    }

    private static float light(float fallback) {
        return testLight >= 0f ? testLight : fallback;
    }

    public static void clearAll() {
        for (Set set : SETS.values()) {
            hide(set);
        }
    }

    static void track(ControllerBlockEntity controller) {
        Set set = SETS.computeIfAbsent(controller, c -> new Set());
        if (!controller.formed() || !controller.running() || controller.getLevel() == null) {
            hide(set);
            return;
        }
        Kind kind = controller.kind;
        if ((kind == Kind.REACTOR && !enableReactor)
                || (kind == Kind.CAPACITOR && !enableCapacitor)
                || (kind == Kind.SUBSTATION && !enableSubstation)) {
            hide(set);
            return;
        }
        boolean reduced = Config.reducedEffects();
        if (reduced != set.lastReduced) {
            hide(set);
            set.lastReduced = reduced;
        }
        if (reduced) {
            trackReduced(controller, set);
            return;
        }
        switch (kind) {
            case CAPACITOR -> trackCapacitor(controller, set);
            case SUBSTATION -> trackSubstation(controller, set);
            default -> trackReactor(controller, set);
        }
    }

    private static void trackReduced(ControllerBlockEntity controller, Set set) {
        int flow = controller.kind == Kind.CAPACITOR ? controller.flow() : -1;
        if (set.shown && set.lastFlow == flow && set.lastReduced) {
            return;
        }
        for (int i = 1; i < MAX_EFFECTS; i++) {
            ArcEffectsClient.hide(set.ids[i]);
        }
        set.lastFlow = flow;
        set.lastReduced = true;
        int c0, cMid, cHi;
        Vec3 center;
        if (controller.kind == Kind.CAPACITOR) {
            BlockPos min = controller.min(), max = controller.max();
            center = new Vec3((min.getX() + max.getX() + 1) * 0.5, (min.getY() + max.getY() + 1) * 0.5, (min.getZ() + max.getZ() + 1) * 0.5);
            if (flow == ControllerBlockEntity.FLOW_CHARGING) {
                c0 = 0x0B4FD0; cMid = 0x38D8FF; cHi = 0xE0C3FF;
            } else {
                c0 = 0x4B1F8A; cMid = 0xB46BFF; cHi = 0xE9D5FF;
            }
        } else if (controller.kind == Kind.SUBSTATION) {
            center = controller.receiverPoint();
            c0 = 0x0E6C78; cMid = 0x18BAC4; cHi = 0xF8D05C;
        } else {
            BlockPos min = controller.min(), max = controller.max();
            center = new Vec3((min.getX() + max.getX() + 1) * 0.5, (min.getY() + max.getY() + 1) * 0.5, (min.getZ() + max.getZ() + 1) * 0.5);
            c0 = 0x0B4FD0; cMid = 0x28D8FF; cHi = 0xF2FBFF;
        }
        ArcEffectsClient.show(set.ids[0], ArcEffects.beam("straight", "motes")
                .color(cMid).colors(c0, cMid, cHi)
                .width(0.01f).count(1).speed(0f).light(light(5f))
                .from(Anchor.at(center)).to(Anchor.at(center.add(0, 0.05, 0))).life(0).silent());
        set.shown = true;
    }

    private static void trackReactor(ControllerBlockEntity controller, Set set) {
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
        int body = 0x28D8FF;
        for (int i = 0; i < REACTOR_ARCS; i++) {
            double y = min.getY() + 1.5 + random.nextDouble() * Math.max(0.5, h - 3.5);
            Vec3 from = new Vec3(min.getX() + w / 2 + (random.nextDouble() - 0.5) * 0.6, y, min.getZ() + d / 2 + (random.nextDouble() - 0.5) * 0.6);
            boolean alongX = random.nextBoolean();
            double toX = alongX ? (random.nextBoolean() ? min.getX() + 1.4 : max.getX() - 0.4) : min.getX() + 1.4 + random.nextDouble() * Math.max(0.1, w - 2.8);
            double toZ = alongX ? min.getZ() + 1.4 + random.nextDouble() * Math.max(0.1, d - 2.8) : (random.nextBoolean() ? min.getZ() + 1.4 : max.getZ() - 0.4);
            Vec3 to = new Vec3(toX, y + (random.nextDouble() - 0.5) * 1.6, toZ);
            ArcEffectsClient.show(set.ids[i], ArcEffects.beam("chain", "lightning").color(body).colors(0x0B4FD0, body, 0xF2FBFF)
                    .arcColors(body, 0xF2FBFF).width(0.5f).light(light(5f)).from(Anchor.at(from)).to(Anchor.at(to)).life(0).silent());
        }
        set.shown = true;
    }

    private static void trackSubstation(ControllerBlockEntity controller, Set set) {
        long beat = controller.getLevel().getGameTime() / 10;
        if (beat == set.beat) {
            return;
        }
        set.beat = beat;
        BlockPos min = controller.min();
        BlockPos max = controller.max();
        int w = max.getX() - min.getX() + 1;
        int h = max.getY() - min.getY() + 1;
        int d = max.getZ() - min.getZ() + 1;
        Vec3 top = controller.receiverPoint();
        double[][] bushings = (w <= 2 && d <= 2)
                ? new double[][] {{min.getX() + 0.45, top.z}, {min.getX() + w - 0.45, top.z}}
                : new double[][] {
                        {min.getX() + 0.55, min.getZ() + 0.55},
                        {min.getX() + w - 0.55, min.getZ() + 0.55},
                        {min.getX() + 0.55, min.getZ() + d - 0.55},
                        {min.getX() + w - 0.55, min.getZ() + d - 0.55}};
        Random random = new Random(beat * 6337L + min.asLong());
        for (int i = 0; i < SUBSTATION_ARCS; i++) {
            double[] b = bushings[random.nextInt(bushings.length)];
            Vec3 from = top;
            Vec3 to;
            if (i == 1 && w >= 3 && h >= 3 && d >= 3) {
                to = new Vec3(top.x + (random.nextDouble() - 0.5) * 0.8, min.getY() + 1.5, top.z + (random.nextDouble() - 0.5) * 0.8);
                from = new Vec3(top.x + (random.nextDouble() - 0.5) * 0.4, max.getY() - 0.2, top.z + (random.nextDouble() - 0.5) * 0.4);
            } else {
                to = new Vec3(b[0], max.getY() + 1.80, b[1]);
            }
            ArcEffectsClient.show(set.ids[i], ArcEffects.beam("chain", "lightning")
                    .color(0x18BAC4).colors(0xDA9822, 0x18BAC4, 0xF8D05C)
                    .arcColors(0xF8D05C, 0x92F2F6).width(0.38f).light(light(5f))
                    .from(Anchor.at(from)).to(Anchor.at(to)).life(0).silent());
        }
        set.shown = true;
    }

    private static void trackCapacitor(ControllerBlockEntity controller, Set set) {
        int flow = controller.flow();
        boolean highCharge = controller.chargeLevel() >= 7;
        long beat = controller.getLevel().getGameTime() / 14;
        if (beat == set.beat && flow == set.lastFlow && highCharge == set.lastHighCharge) {
            return;
        }
        set.beat = beat;
        set.lastFlow = flow;
        set.lastHighCharge = highCharge;

        BlockPos min = controller.min();
        BlockPos max = controller.max();
        double w = max.getX() - min.getX() + 1;
        double h = max.getY() - min.getY() + 1;
        double d = max.getZ() - min.getZ() + 1;
        double cx = min.getX() + w * 0.5;
        double cz = min.getZ() + d * 0.5;
        Random random = new Random(beat * 4999L + min.asLong() + flow * 131L);

        // Slots 0..1: 2 Rising Mote Streams inside the chamber
        if ((capMask & 1) != 0) {
            int mCore, mMid, mHi, moteCount;
            float moteWidth, moteSpeed, moteLight;
            if (flow == ControllerBlockEntity.FLOW_CHARGING) {
                mCore = 0x1D4ED8; mMid = 0x38D8FF; mHi = 0xE9D5FF;
                moteWidth = 0.45f; moteSpeed = 1.2f; moteCount = 16; moteLight = 5f;
            } else if (flow == ControllerBlockEntity.FLOW_DISCHARGING) {
                mCore = 0x6D28D9; mMid = 0xC084FC; mHi = 0xFFFFFF;
                moteWidth = 0.42f; moteSpeed = 1.1f; moteCount = 14; moteLight = 5f;
            } else {
                mCore = 0x4B1F8A; mMid = 0xA855F7; mHi = 0xE9D5FF;
                moteWidth = 0.35f; moteSpeed = 0.6f; moteCount = 10; moteLight = 4f;
            }
            for (int i = 0; i < 2; i++) {
                double ang = (beat * 0.65) + i * Math.PI;
                double ox = Math.cos(ang) * Math.max(0.8, w * 0.22);
                double oz = Math.sin(ang) * Math.max(0.8, d * 0.22);
                Vec3 from = new Vec3(cx + ox, min.getY() + 1.4, cz + oz);
                Vec3 to = new Vec3(cx + ox * 0.65, max.getY() - 0.6, cz + oz * 0.65);
                ArcEffectsClient.show(set.ids[i], ArcEffects.beam("bezier", "motes")
                        .color(mMid).colors(mCore, mMid, mHi)
                        .width(moteWidth).speed(moteSpeed).count(moteCount).light(light(moteLight))
                        .from(Anchor.at(from)).to(Anchor.at(to)).life(0).silent());
            }
        } else {
            ArcEffectsClient.hide(set.ids[0]);
            ArcEffectsClient.hide(set.ids[1]);
        }

        // Slots 2..4: Curved Plasma Flux Ribbons (2 idle, 3 charging/discharging)
        int ribbons = (capMask & 2) == 0 ? 0 : (flow == ControllerBlockEntity.FLOW_IDLE ? 2 : 3);
        int pCore, pMid, pHi;
        float pWidth, pSpeed, pLight;
        if (flow == ControllerBlockEntity.FLOW_CHARGING) {
            pCore = 0x0B4FD0; pMid = 0x38D8FF; pHi = 0xE0C3FF;
            pWidth = 0.42f; pSpeed = 0.95f; pLight = 5f;
        } else if (flow == ControllerBlockEntity.FLOW_DISCHARGING) {
            pCore = 0x5B21B6; pMid = 0xB46BFF; pHi = 0xFFFFFF;
            pWidth = 0.42f; pSpeed = 0.95f; pLight = 5f;
        } else {
            pCore = 0x4B1F8A; pMid = 0x9B4DFF; pHi = 0xE9D5FF;
            pWidth = 0.32f; pSpeed = 0.55f; pLight = 4f;
        }
        for (int i = 0; i < 3; i++) {
            UUID id = set.ids[2 + i];
            if (i >= ribbons) {
                ArcEffectsClient.hide(id);
                continue;
            }
            double yCore = min.getY() + 1.8 + random.nextDouble() * Math.max(0.6, h - 3.6);
            Vec3 corePt = new Vec3(cx + (random.nextDouble() - 0.5) * 0.5, yCore, cz + (random.nextDouble() - 0.5) * 0.5);
            double edgeAng = random.nextDouble() * Math.PI * 2.0;
            double rx = Math.max(1.2, w * 0.5 - 1.3);
            double rz = Math.max(1.2, d * 0.5 - 1.3);
            Vec3 wallPt = new Vec3(
                    cx + Math.cos(edgeAng) * rx,
                    min.getY() + 1.6 + random.nextDouble() * Math.max(0.6, h - 3.2),
                    cz + Math.sin(edgeAng) * rz);
            Vec3 from;
            Vec3 to;
            if (flow == ControllerBlockEntity.FLOW_CHARGING) {
                from = wallPt;
                to = corePt;
            } else if (flow == ControllerBlockEntity.FLOW_DISCHARGING) {
                from = corePt;
                to = wallPt;
            } else {
                double opp = edgeAng + Math.PI * (0.75 + random.nextDouble() * 0.5);
                from = wallPt;
                to = new Vec3(
                        cx + Math.cos(opp) * rx,
                        min.getY() + 1.6 + random.nextDouble() * Math.max(0.6, h - 3.2),
                        cz + Math.sin(opp) * rz);
            }
            ArcEffectsClient.show(id, ArcEffects.beam("bezier", "plasma")
                    .color(pMid).colors(pCore, pMid, pHi)
                    .width(pWidth).speed(pSpeed).light(light(pLight))
                    .from(Anchor.at(from)).to(Anchor.at(to)).life(0).silent());
        }

        // Slot 5: High-charge roof containment spire aura (only at chargeLevel >= 7)
        if (highCharge && (capMask & 4) != 0) {
            Vec3 spireBot = new Vec3(cx, max.getY() + 1.5, cz);
            Vec3 spireTop = new Vec3(cx, max.getY() + 3.0, cz);
            ArcEffectsClient.show(set.ids[5], ArcEffects.beam("helix", "laser")
                    .color(0x38D8FF).colors(0x5B21B6, 0x38D8FF, 0xF2FBFF)
                    .width(0.28f).speed(0.75f).light(light(6f))
                    .from(Anchor.at(spireBot)).to(Anchor.at(spireTop)).life(0).silent());
        } else {
            ArcEffectsClient.hide(set.ids[5]);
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
            set.lastFlow = -1;
            set.lastHighCharge = false;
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
        if (mc.level == null || !Config.reducedEffects() || mc.level.getGameTime() % 3 != 0) {
            return;
        }
        for (Map.Entry<ControllerBlockEntity, Set> entry : SETS.entrySet()) {
            ControllerBlockEntity c = entry.getKey();
            if (!c.formed() || !c.running()) {
                continue;
            }
            if (c.kind == Kind.SUBSTATION) {
                Vec3 r = c.receiverPoint();
                DustParticleOptions dust = new DustParticleOptions(new org.joml.Vector3f(0.094f, 0.729f, 0.769f), 1.0f);
                for (int i = 0; i < 2; i++) {
                    double ox = (PARTICLE_RNG.nextDouble() - 0.5) * 0.8;
                    double oy = (PARTICLE_RNG.nextDouble() - 0.5) * 0.5;
                    double oz = (PARTICLE_RNG.nextDouble() - 0.5) * 0.8;
                    mc.level.addParticle(dust, r.x + ox, r.y + oy, r.z + oz, 0, 0.02, 0);
                }
                if (PARTICLE_RNG.nextBoolean()) {
                    mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, r.x, r.y, r.z,
                            (PARTICLE_RNG.nextDouble() - 0.5) * 0.08, 0.04, (PARTICLE_RNG.nextDouble() - 0.5) * 0.08);
                }
            } else {
                BlockPos min = c.min(), max = c.max();
                double rx = Math.max(0.4, (max.getX() - min.getX() - 1.5) * 0.5);
                double ry = Math.max(0.4, (max.getY() - min.getY() - 1.5) * 0.5);
                double rz = Math.max(0.4, (max.getZ() - min.getZ() - 1.5) * 0.5);
                double cx = (min.getX() + max.getX() + 1) * 0.5;
                double cy = (min.getY() + max.getY() + 1) * 0.5;
                double cz = (min.getZ() + max.getZ() + 1) * 0.5;
                org.joml.Vector3f rgb = c.kind == Kind.CAPACITOR
                        ? (c.flow() == ControllerBlockEntity.FLOW_CHARGING ? new org.joml.Vector3f(0.22f, 0.847f, 1.0f) : new org.joml.Vector3f(0.706f, 0.42f, 1.0f))
                        : new org.joml.Vector3f(0.157f, 0.847f, 1.0f);
                DustParticleOptions dust = new DustParticleOptions(rgb, 1.0f);
                for (int i = 0; i < 2; i++) {
                    double px = cx + (PARTICLE_RNG.nextDouble() * 2 - 1) * rx;
                    double py = cy + (PARTICLE_RNG.nextDouble() * 2 - 1) * ry;
                    double pz = cz + (PARTICLE_RNG.nextDouble() * 2 - 1) * rz;
                    mc.level.addParticle(dust, px, py, pz, 0, c.kind == Kind.CAPACITOR ? 0.04 : 0.01, 0);
                }
                if (PARTICLE_RNG.nextInt(3) == 0) {
                    mc.level.addParticle(c.kind == Kind.CAPACITOR ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK,
                            cx + (PARTICLE_RNG.nextDouble() - 0.5) * 1.2,
                            cy + (PARTICLE_RNG.nextDouble() - 0.5) * 1.2,
                            cz + (PARTICLE_RNG.nextDouble() - 0.5) * 1.2,
                            0, 0.02, 0);
                }
            }
        }
    }
}
