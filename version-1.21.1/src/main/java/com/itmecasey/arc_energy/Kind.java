package com.itmecasey.arc_energy;

/** The five screens, and what sits in each one's slots. */
public enum Kind {
    PULVERIZER("arc_pulverizer", 2, "speed", "efficiency", "capacity"),
    REFINER("resonance_refiner", 3, "speed", "efficiency", "capacity"),
    INFUSER("arc_infuser", 3, "speed", "efficiency", "capacity"),
    REACTOR("reactor_controller", 4),
    CAPACITOR("capacitor_controller", 0),
    SUBSTATION("substation_controller", 0),
    PYLON("pylon_base", 0, "range", "speed", "capacity", "efficiency", "parallel");

    public final String block;
    /** Slots before the chips. */
    public final int plain;
    public final String[] chips;

    Kind(String block, int plain, String... chips) {
        this.block = block;
        this.plain = plain;
        this.chips = chips;
    }

    public int slots() {
        return plain + chips.length;
    }
}
