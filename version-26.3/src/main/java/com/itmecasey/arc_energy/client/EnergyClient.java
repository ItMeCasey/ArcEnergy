package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.item.GuideBookItem;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;

public final class EnergyClient {
    private EnergyClient() {
    }

    public static void init() {
        Menus.ALL.values().forEach(menu -> BarelyCoreClient.screen(menu, ArcScreen::new));
        BarelyCoreClient.blockEntityRenderer(ModContent::reactorType, context -> new StructureRenderer());
        BarelyCoreClient.blockEntityRenderer(ModContent::capacitorType, context -> new StructureRenderer());
        BarelyCoreClient.blockEntityRenderer(ModContent::pylonType, context -> new PylonRenderer());
        BarelyCoreClient.tick(PylonArcs::tick);
        BarelyCoreClient.tick(StructureArcs::tick);
        GuideBookItem.opener = () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new GuideScreen());
    }
}
