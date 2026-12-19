package com.itmecasey.arc_energy;

/** Every number in the mod that depends on size, parts or chips. Plain Java. */
public final class Rules {
    public static final int COIL_FE = 2_500;
    public static final long COIL_STORE = 50_000_000L;
    public static final int BUS_IO = 100_000;
    public static final int BUS_BUFFER = 2_500_000;
    public static final int COIL_HEAT = 220;
    public static final int FRAME_COOLING = 180;
    public static final int CASING_HEAT = 500;
    public static final int BASE_HEAT_CAPACITY = 10_000;
    /** Fuel units in one Charged Arc Fuel Rod: one coil with no frames burns one unit a tick. */
    public static final double ROD_UNITS = 6_000;
    /** Ticks of running one catalyst lasts. */
    public static final int CATALYST_TICKS = 36_000;

    private Rules() {
    }

    public static double sizeMultiplier(int w, int h, int d) {
        return 1 + 0.04 * Math.sqrt((double) w * h * d);
    }

    public static long generation(int coils, int w, int h, int d, boolean heliox) {
        return (long) (coils * (double) COIL_FE * sizeMultiplier(w, h, d) * (heliox ? 1.75 : 1));
    }

    public static double burn(int coils, int frames, boolean voltite) {
        return coils * (voltite ? 0.70 : 1) / (1 + 0.06 * frames);
    }

    public static double heatMade(int coils, boolean voltite, boolean heliox) {
        return coils * COIL_HEAT * (voltite ? 0.80 : 1) * (heliox ? 1.45 : 1);
    }

    public static double cooling(int frames) {
        return (double) frames * FRAME_COOLING;
    }

    public static double heatCapacity(int casings) {
        return BASE_HEAT_CAPACITY + (double) casings * CASING_HEAT;
    }

    /** Share of full power a throttled reactor runs at: full to half heat, then down to what its cooling can carry. */
    public static double throttle(double heatFraction, double made, double cooling) {
        if (heatFraction <= 0.5 || made <= cooling) {
            return 1;
        }
        double floor = Math.max(0.05, cooling / made);
        return 1 - Math.min(1, (heatFraction - 0.5) * 2) * (1 - floor);
    }

    public static long capacity(int coils, int w, int h, int d) {
        return (long) (coils * (double) COIL_STORE * sizeMultiplier(w, h, d));
    }

    // Pylon, by chip tier 0 (bare) to 5.
    private static final int[] PYLON_RANGE = {12, 20, 28, 38, 50, 64};
    private static final int[] PYLON_RATE = {50_000, 80_000, 115_000, 155_000, 200_000, 250_000};
    private static final int[] PYLON_BUFFER = {3_000_000, 8_000_000, 16_000_000, 30_000_000, 60_000_000, 100_000_000};
    private static final double[] PYLON_BLEED = {0.005, 0.004, 0.003, 0.002, 0.001, 0};

    private static int tier(int tier) {
        return Math.clamp(tier, 0, 5);
    }

    public static int pylonRange(int tier) {
        return PYLON_RANGE[tier(tier)];
    }

    public static int pylonRate(int tier) {
        return PYLON_RATE[tier(tier)];
    }

    public static int pylonBuffer(int tier) {
        return PYLON_BUFFER[tier(tier)];
    }

    public static int pylonLinks(int tier) {
        return 1 + tier(tier);
    }

    /** Share of the sent FE that arrives over this distance. */
    public static double pylonArrives(double distance, int range, int efficiencyTier) {
        double past = Math.max(0, distance - range / 2.0);
        return Math.max(0, 1 - past * PYLON_BLEED[tier(efficiencyTier)]);
    }

    // The two processing machines.
    private static final int[] MACHINE_BUFFER = {1_000_000, 2_500_000, 5_000_000, 10_000_000, 25_000_000, 50_000_000};

    public static int machineBuffer(int tier) {
        return MACHINE_BUFFER[tier(tier)];
    }

    public static int machineTicks(int recipeTicks, int speedTier) {
        return Math.max(1, recipeTicks / (1 + tier(speedTier)));
    }

    public static int machineEnergy(int recipeEnergy, int efficiencyTier) {
        return (int) (recipeEnergy * (1 - 0.1 * tier(efficiencyTier)));
    }

    // Substation transfer buffer and bus throughput, by coil count (0 coils allowed on 2x2x2).
    public static final int SUBSTATION_MIN = 2;
    public static final int SUBSTATION_MAX = 4;
    public static final long SUBSTATION_BUFFER_PER_COIL = 1_000_000L;
    public static final int SUBSTATION_RATE_PER_COIL = 250_000;

    public static long substationBuffer(int coils) {
        return (1L + Math.max(0, coils)) * SUBSTATION_BUFFER_PER_COIL;
    }

    public static int substationRate(int coils) {
        return (1 + Math.max(0, coils)) * SUBSTATION_RATE_PER_COIL;
    }
}
