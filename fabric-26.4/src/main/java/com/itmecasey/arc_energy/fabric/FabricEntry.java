package com.itmecasey.arc_energy.fabric;

import com.itmecasey.arc_energy.ArcEnergy;
import com.itmecasey.arc_energy.compat.RecipeSyncPacket;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
// core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.GenerationStep;

/** Fabric 26.3 main entry point. */
public final class FabricEntry implements ModInitializer {
    @Override
    public void onInitialize() {
        ArcEnergy.init(FabricLoader.getInstance().getGameDir());
        // Forge/NeoForge biome modifier JSON is not applied by Fabric.
        for (String ore : new String[] {"astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore"}) {
            BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_OVERWORLD),
                    GenerationStep.Decoration.UNDERGROUND_ORES,
                    ResourceKey.create(Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath("arc_energy", ore)));
        }
        // core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) ->
                server.getPlayerList().getPlayers().forEach(RecipeSyncPacket::sendTo));
    }
}
