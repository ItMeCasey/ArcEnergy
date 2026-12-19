package com.itmecasey.arc_energy.neoforge;

import com.itmecasey.arc_energy.ArcEnergy;
import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.arc_energy.client.EnergyClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(ModInfo.ID)
public final class NeoForgeEntry {
    public NeoForgeEntry() {
        ArcEnergy.init(net.neoforged.fml.loading.FMLPaths.GAMEDIR.get());
        // core-bypass: BarelyCoreEvents has no datapack reload/sync event; required for recipe viewer sync
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.OnDatapackSyncEvent event) -> event.getRelevantPlayers()
                        .forEach(com.itmecasey.arc_energy.compat.RecipeSyncPacket::sendTo));
        boolean client = FMLEnvironment.getDist() == Dist.CLIENT;
        if (client) {
            EnergyClient.init();
            NeoForgeSections.install();
        }
        if (System.getenv("MOD_SELFTEST") != null) {
            dev("SelfTest");
        }
        if (client && System.getenv("ARC_ENERGY_TOUR") != null) {
            dev("Tour");
        }
    }

    /** The self test and the client tour only exist in builds made with -PdevTools. */
    private static void dev(String name) {
        try {
            Class.forName("com.itmecasey.arc_energy.neoforge.dev." + name).getMethod("install").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + " is not in this build (run with -PdevTools)", e);
        }
    }
}
