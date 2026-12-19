package com.itmecasey.arc_energy.fabric;

import com.itmecasey.arc_energy.client.EnergyClient;
import net.fabricmc.api.ClientModInitializer;

/** Fabric 1.20.1 client entry point. */
public final class FabricClientEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EnergyClient.init();
    }
}
