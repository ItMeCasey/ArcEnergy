package com.itmecasey.arc_energy.neoforge;

import com.itmecasey.arc_energy.ArcEnergy;
import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.arc_energy.client.EnergyClient;
import com.itmecasey.arc_energy.compat.RecipeSyncPacket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

@Mod(ModInfo.ID)
public final class NeoForgeEntry {
    public NeoForgeEntry() {
        ArcEnergy.init(FMLPaths.GAMEDIR.get());
        // core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
        NeoForge.EVENT_BUS.addListener(
                (OnDatapackSyncEvent event) -> event.getRelevantPlayers().forEach(RecipeSyncPacket::sendTo));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            EnergyClient.init();
        }
    }
}
