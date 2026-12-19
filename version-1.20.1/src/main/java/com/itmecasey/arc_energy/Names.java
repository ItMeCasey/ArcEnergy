package com.itmecasey.arc_energy;

import java.util.List;

public final class Names {
    public static final List<String> ORES = List.of("astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore",
            "deepslate_astrite_ore", "deepslate_resonite_ore", "deepslate_voltite_ore", "deepslate_heliox_ore");
    public static final List<String> BLOCKS = List.of("astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore",
            "deepslate_astrite_ore", "deepslate_resonite_ore", "deepslate_voltite_ore", "deepslate_heliox_ore",
            "arc_pulverizer", "resonance_refiner", "arc_infuser", "reactor_casing", "arc_glass", "coil_core", "stabilizer_frame",
            "matrix_bus", "reactor_controller", "capacitor_controller", "substation_controller",
            "pylon_base", "pylon_mast", "pylon_crown");
    public static final List<String> ENTITIES = List.of("arc_pulverizer", "resonance_refiner", "arc_infuser", "reactor_controller", "capacitor_controller",
            "substation_controller", "matrix_bus", "pylon_base");
    public static final List<String> PLAIN_ITEMS = List.of("astrite_dust", "resonite_dust", "empty_arc_fuel_rod", "charged_arc_fuel_rod", "voltite_crystal",
            "heliox_prism", "depleted_resonance_slag",
            "astrite_steel_ingot", "resonite_alloy_ingot", "voltite_alloy_ingot", "heliox_alloy_ingot", "arcsteel_ingot");
    public static final List<String> ITEMS = java.util.stream.Stream.of(BLOCKS, PLAIN_ITEMS, List.of("pylon_linker", "guide_book"))
            .flatMap(List::stream).toList();

    private Names() {
    }
}
