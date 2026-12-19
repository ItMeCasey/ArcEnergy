package com.itmecasey.arc_energy.fabric;

import com.itmecasey.arc_energy.ArcEnergy;
import com.itmecasey.arc_energy.compat.RecipeSyncPacket;
import net.fabricmc.api.ModInitializer;
// core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric 1.20.1 main entry point. */
public final class FabricEntry implements ModInitializer {
    @Override
    public void onInitialize() {
        ArcEnergy.init(FabricLoader.getInstance().getGameDir());
        // core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) ->
                server.getPlayerList().getPlayers().forEach(RecipeSyncPacket::sendTo));
    }
}
