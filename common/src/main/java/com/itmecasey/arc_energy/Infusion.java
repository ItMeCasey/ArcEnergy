package com.itmecasey.arc_energy;

/** Internal infusion buffer types consumed by the Arc Infuser. */
public enum Infusion {
    NONE("", "", 0xFF556070, 0),
    ASTRITE("astrite", "astrite_dust", 0xFF2EC4D6, 400),
    RESONITE("resonite", "resonite_dust", 0xFF9C52E2, 400),
    VOLTITE("voltite", "voltite_crystal", 0xFF40D472, 400),
    HELIOX("heliox", "heliox_prism", 0xFFF0AA32, 400),
    SLAG("slag", "depleted_resonance_slag", 0xFFE8A43C, 400);

    public static final int CAPACITY = 1_000;

    public final String id;
    public final String itemId;
    public final int color;
    public final int yieldMb;

    Infusion(String id, String itemId, int color, int yieldMb) {
        this.id = id;
        this.itemId = itemId;
        this.color = color;
        this.yieldMb = yieldMb;
    }

    public static Infusion byId(String id) {
        if (id == null || id.isEmpty()) {
            return NONE;
        }
        for (Infusion inf : values()) {
            if (inf.id.equals(id)) {
                return inf;
            }
        }
        return NONE;
    }

    public static Infusion byOrdinal(int ordinal) {
        Infusion[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : NONE;
    }

    public static Infusion byItemId(String itemPath) {
        if (itemPath == null || itemPath.isEmpty()) {
            return NONE;
        }
        for (Infusion inf : values()) {
            if (inf != NONE && inf.itemId.equals(itemPath)) {
                return inf;
            }
        }
        return NONE;
    }
}
