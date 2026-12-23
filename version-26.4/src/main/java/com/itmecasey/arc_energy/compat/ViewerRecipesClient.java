package com.itmecasey.arc_energy.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/** Client-only bridge, never loaded by the dedicated-server recipe collector. */
final class ViewerRecipesClient {
    private ViewerRecipesClient() {}
    static MinecraftServer singleplayerServer() {
        return Minecraft.getInstance().getSingleplayerServer();
    }
}
