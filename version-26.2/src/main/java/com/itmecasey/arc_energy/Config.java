package com.itmecasey.arc_energy;

import com.itmecasey.barelycore.api.config.BarelyCoreConfigs;
import java.util.function.Supplier;

public final class Config {
    public enum Overheat { SHUTDOWN, THROTTLE, MELTDOWN }

    public static Supplier<Integer> minSize = () -> 5;
    public static Supplier<Integer> maxSize = () -> 64;
    public static Supplier<Integer> maxWidth = () -> -1;
    public static Supplier<Integer> maxHeight = () -> -1;
    public static Supplier<Integer> maxDepth = () -> -1;
    public static Supplier<Integer> blocksPerTick = () -> 4096;
    public static Supplier<Overheat> overheat = () -> Overheat.SHUTDOWN;
    public static Supplier<Boolean> reducedEffects = () -> false;
    /** Dev/benchmark override; null uses the client config value. */
    public static volatile Boolean reducedEffectsOverride;

    private Config() {
    }

    /** Resolve the per-axis -1 sentinel exactly as the multiblock validator does. */
    private static int axisLimit(Supplier<Integer> axis) {
        int limit = axis.get();
        return limit < 0 ? maxSize.get() : limit;
    }

    public static int maxWidthLimit() {
        return axisLimit(maxWidth);
    }

    public static int maxHeightLimit() {
        return axisLimit(maxHeight);
    }

    public static int maxDepthLimit() {
        return axisLimit(maxDepth);
    }

    public static boolean reducedEffects() {
        Boolean ov = reducedEffectsOverride;
        return ov != null ? ov : reducedEffects.get();
    }

    public static void registerClient(Runnable onChange) {
        BarelyCoreConfigs.Builder b = BarelyCoreConfigs.builder(ModInfo.ID, BarelyCoreConfigs.Side.CLIENT, "arc_energy-client.toml");
        b.push("effects");
        reducedEffects = b.comment("Use lightweight glow and particles instead of full Arc Effects beams on multiblocks and pylons")
                .translation("config.arc_energy.reduced_effects")
                .define("reduced_effects", false);
        b.pop();
        if (onChange != null) {
            b.onChange(onChange);
        }
        b.register();
    }

    static void register() {
        BarelyCoreConfigs.Builder b = BarelyCoreConfigs.builder(ModInfo.ID, BarelyCoreConfigs.Side.SYNCED, "arc_energy-common.toml");
        b.push("multiblock");
        minSize = b.comment("Smallest side of a reactor or capacitor, in blocks").define("min_size", 5, 5, 64);
        maxSize = b.comment("Largest side of a reactor or capacitor, in blocks").define("max_size", 64, 3, 128);
        maxWidth = b.comment("Largest width (X). -1 uses max_size").define("max_width", -1, -1, 128);
        maxHeight = b.comment("Largest height (Y). -1 uses max_size").define("max_height", -1, -1, 128);
        maxDepth = b.comment("Largest depth (Z). -1 uses max_size").define("max_depth", -1, -1, 128);
        blocksPerTick = b.comment("Blocks checked per tick while a structure is validated").define("validation_blocks_per_tick", 4096, 256, 262144);
        b.pop();
        b.push("reactor");
        overheat = b.comment("What a reactor does at full heat: SHUTDOWN until it has cooled, THROTTLE its output, or MELTDOWN (explode)")
                .define("overheat", Overheat.SHUTDOWN);
        b.pop();
        b.register();
    }
}
