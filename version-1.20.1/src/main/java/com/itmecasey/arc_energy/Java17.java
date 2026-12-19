package com.itmecasey.arc_energy;

/** Java 21 Math.clamp helper for the 1.20.1 Java 17 builds. */
public final class Java17 {
    private Java17() {
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}

