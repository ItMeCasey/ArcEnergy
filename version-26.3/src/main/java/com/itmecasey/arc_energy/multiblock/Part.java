package com.itmecasey.arc_energy.multiblock;

public enum Part {
    CASING("reactor_casing", true, false),
    GLASS("arc_glass", true, false),
    COIL("coil_core", false, true),
    FRAME("stabilizer_frame", false, true),
    BUS("matrix_bus", true, false),
    REACTOR("reactor_controller", true, false),
    CAPACITOR("capacitor_controller", true, false),
    SUBSTATION("substation_controller", true, false);

    public final String id;
    public final boolean shell;
    public final boolean interior;

    Part(String id, boolean shell, boolean interior) {
        this.id = id;
        this.shell = shell;
        this.interior = interior;
    }
}
