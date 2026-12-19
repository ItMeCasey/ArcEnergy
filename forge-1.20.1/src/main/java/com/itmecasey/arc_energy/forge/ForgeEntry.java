package com.itmecasey.arc_energy.forge;

import com.itmecasey.arc_energy.ArcEnergy;
import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.arc_energy.client.EnergyClient;
import com.itmecasey.arc_energy.compat.RecipeSyncPacket;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/** Forge 1.20.1 entry point. Registration, menus, storage, configs, and events go through Barely Core. */
@Mod(ModInfo.ID)
public final class ForgeEntry {
    public ForgeEntry() {
        ArcEnergy.init(FMLPaths.GAMEDIR.get());
        // core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
        MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() != null) {
                RecipeSyncPacket.sendTo(event.getPlayer());
            } else {
                event.getPlayerList().getPlayers().forEach(RecipeSyncPacket::sendTo);
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            EnergyClient.init();
        }
    }
}
