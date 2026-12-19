package com.itmecasey.arc_energy;

import com.itmecasey.barelycore.api.material.MaterialAsset;
import com.itmecasey.barelycore.api.material.MaterialAssets;
import com.itmecasey.barelycore.api.material.MaterialData;
import com.itmecasey.barelycore.api.material.MaterialEffect;
import com.itmecasey.barelycore.api.material.MaterialForm;
import com.itmecasey.barelycore.api.material.MaterialItem;
import com.itmecasey.barelycore.api.material.OreWorldgen;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Arc Energy ores (stone + deepslate), dusts, crystals, prisms, and ore worldgen via Barely Core 2026.12.12. */
public final class ArcMaterials {
    public static final List<MaterialItem> ORES = List.of(
            // Stone ores use variant 0 (RGB block/iron_ore.png) to avoid Barely Core's gamma-lifted grayscale block/stone.png.
            new MaterialItem(ModInfo.ID, "astrite_ore", "Astrite Ore", MaterialForm.ORE, 0x2EC4D6,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.SHIMMER, 0),
            new MaterialItem(ModInfo.ID, "resonite_ore", "Resonite Ore", MaterialForm.ORE, 0x9C52E2,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.PULSE, 0),
            new MaterialItem(ModInfo.ID, "voltite_ore", "Voltite Ore", MaterialForm.ORE, 0x40D472,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.SPARKS, 0),
            new MaterialItem(ModInfo.ID, "heliox_ore", "Heliox Ore", MaterialForm.ORE, 0xF0AA32,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.EMBERS, 0),
            new MaterialItem(ModInfo.ID, "deepslate_astrite_ore", "Deepslate Astrite Ore", MaterialForm.DEEPSLATE_ORE, 0x2EC4D6,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.SHIMMER, 3),
            new MaterialItem(ModInfo.ID, "deepslate_resonite_ore", "Deepslate Resonite Ore", MaterialForm.DEEPSLATE_ORE, 0x9C52E2,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.PULSE, 1),
            new MaterialItem(ModInfo.ID, "deepslate_voltite_ore", "Deepslate Voltite Ore", MaterialForm.DEEPSLATE_ORE, 0x40D472,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.SPARKS, 4),
            new MaterialItem(ModInfo.ID, "deepslate_heliox_ore", "Deepslate Heliox Ore", MaterialForm.DEEPSLATE_ORE, 0xF0AA32,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.EMBERS, 2));

    public static final List<MaterialItem> ITEMS = List.of(
            new MaterialItem(ModInfo.ID, "astrite_dust", "Astrite Dust", MaterialForm.DUST, 0x2EC4D6,
                    MaterialEffect.SHIMMER),
            new MaterialItem(ModInfo.ID, "resonite_dust", "Resonite Dust", MaterialForm.DUST, 0x9C52E2,
                    MaterialEffect.PULSE),
            new MaterialItem(ModInfo.ID, "voltite_crystal", "Voltite Crystal", MaterialForm.CRYSTAL, 0x40D472,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.SPARKS, 0),
            new MaterialItem(ModInfo.ID, "heliox_prism", "Heliox Prism", MaterialForm.PRISM, 0xF0AA32,
                    MaterialItem.NO_SECONDARY_COLOR, MaterialEffect.EMBERS, 0),
            new MaterialItem(ModInfo.ID, "astrite_steel_ingot", "Astrite Steel Ingot", MaterialForm.INGOT, 0x3B8CA6,
                    MaterialEffect.SHIMMER),
            new MaterialItem(ModInfo.ID, "resonite_alloy_ingot", "Resonant Copper Ingot", MaterialForm.INGOT, 0x9E59B8,
                    MaterialEffect.PULSE),
            new MaterialItem(ModInfo.ID, "voltite_alloy_ingot", "Voltite Alloy Ingot", MaterialForm.INGOT, 0x3BB878,
                    MaterialEffect.SPARKS),
            new MaterialItem(ModInfo.ID, "heliox_alloy_ingot", "Heliox Alloy Ingot", MaterialForm.INGOT, 0xE89B2E,
                    MaterialEffect.EMBERS),
            new MaterialItem(ModInfo.ID, "arcsteel_ingot", "Arcsteel Ingot", MaterialForm.INGOT, 0x5E6A7A,
                    MaterialEffect.PULSE));

    public static final List<OreWorldgen.OreSpec> WORLDGEN = List.of(
            OreWorldgen.builder(ModInfo.ID, "astrite_ore")
                    .stoneOre("arc_energy:astrite_ore").deepslateOre("arc_energy:deepslate_astrite_ore")
                    .veinSize(6).veinsPerChunk(8).heightRange(-64, 16).triangle(false).build(),
            OreWorldgen.builder(ModInfo.ID, "resonite_ore")
                    .stoneOre("arc_energy:resonite_ore").deepslateOre("arc_energy:deepslate_resonite_ore")
                    .veinSize(5).veinsPerChunk(7).heightRange(-64, 0).triangle(false).build(),
            OreWorldgen.builder(ModInfo.ID, "voltite_ore")
                    .stoneOre("arc_energy:voltite_ore").deepslateOre("arc_energy:deepslate_voltite_ore")
                    .veinSize(3).veinsPerChunk(4).heightRange(-64, -16).triangle(false).build(),
            OreWorldgen.builder(ModInfo.ID, "heliox_ore")
                    .stoneOre("arc_energy:heliox_ore").deepslateOre("arc_energy:deepslate_heliox_ore")
                    .veinSize(3).veinsPerChunk(4).heightRange(-64, -24).triangle(false).build());

    public static final List<MaterialItem> ALL;

    static {
        List<MaterialItem> all = new ArrayList<>(ORES.size() + ITEMS.size());
        all.addAll(ORES);
        all.addAll(ITEMS);
        ALL = List.copyOf(all);
    }

    private ArcMaterials() {
    }

    /** Generates Core animated material textures, .mcmeta, models, blockstates, lang, tags, loot tables, and ore worldgen. */
    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            throw new IllegalArgumentException("Usage: ArcMaterials <resourcesRoot>");
        }
        Path root = Path.of(args[0]).toAbsolutePath().normalize();

        // Preserve custom Fortune/Silk-Touch crystal/prism loot tables for Voltite & Heliox ores (stone & deepslate).
        List<String> customLoot = List.of(
                "data/" + ModInfo.ID + "/loot_table/blocks/voltite_ore.json",
                "data/" + ModInfo.ID + "/loot_table/blocks/deepslate_voltite_ore.json",
                "data/" + ModInfo.ID + "/loot_table/blocks/heliox_ore.json",
                "data/" + ModInfo.ID + "/loot_table/blocks/deepslate_heliox_ore.json");
        Map<Path, byte[]> saved = new LinkedHashMap<>();
        for (String rel : customLoot) {
            Path p = root.resolve(rel);
            if (Files.isRegularFile(p)) {
                saved.put(p, Files.readAllBytes(p));
            }
        }

        MaterialAssets.install(root, ALL, true);
        MaterialData.install(root, ALL, true);

        // Emit OreWorldgen features, placed_features, and NeoForge/Forge biome_modifiers.
        int worldgenFiles = 0;
        for (OreWorldgen.OreSpec spec : WORLDGEN) {
            for (MaterialAsset asset : OreWorldgen.create(spec)) {
                Path target = root.resolve(asset.path()).normalize();
                Files.createDirectories(target.getParent());
                Files.write(target, asset.contents());
                worldgenFiles++;
            }
        }
        Files.deleteIfExists(root.resolve("data/" + ModInfo.ID + "/neoforge/biome_modifier/ores.json"));

        for (Map.Entry<Path, byte[]> entry : saved.entrySet()) {
            Files.write(entry.getKey(), entry.getValue());
        }
        System.out.println("ArcMaterials: installed " + ALL.size() + " material entries + " + worldgenFiles
                + " worldgen files into " + root + " (preserved " + saved.size() + " custom ore loot tables)");
    }
}
