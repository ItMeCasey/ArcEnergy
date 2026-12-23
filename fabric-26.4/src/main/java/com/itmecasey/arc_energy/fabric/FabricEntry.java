package com.itmecasey.arc_energy.fabric;

import com.itmecasey.arc_energy.ArcEnergy;
import com.itmecasey.arc_energy.compat.RecipeSyncPacket;
import net.fabricmc.api.ModInitializer;
// core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import com.itmecasey.arc_energy.pylon.PylonBlock;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric 26.3 main entry point. */
public final class FabricEntry implements ModInitializer {
    @Override
    public void onInitialize() {
        ArcEnergy.init(FabricLoader.getInstance().getGameDir());
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> PylonBlock.repairOrphanedParts(level, chunk));
        // core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) ->
                server.getPlayerList().getPlayers().forEach(RecipeSyncPacket::sendTo));
    }
}
