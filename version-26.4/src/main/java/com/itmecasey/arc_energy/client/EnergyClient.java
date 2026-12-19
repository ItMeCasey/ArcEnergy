package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Config;
import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.arc_energy.item.GuideBookItem;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;

public final class EnergyClient {
    private EnergyClient() {
    }

    public static void init() {
        Config.registerClient(() -> {
            StructureArcs.clearAll();
            PylonArcs.clearAll();
        });
        BarelyCoreClient.configScreen(ModInfo.ID);
        Menus.ALL.values().forEach(menu -> BarelyCoreClient.screen(menu, ArcScreen::new));
        BarelyCoreClient.blockEntityRenderer(ModContent::reactorType, context -> new StructureRenderer());
        BarelyCoreClient.blockEntityRenderer(ModContent::capacitorType, context -> new StructureRenderer());
        BarelyCoreClient.blockEntityRenderer(ModContent::substationType, context -> new StructureRenderer());
        BarelyCoreClient.blockEntityRenderer(ModContent::pylonType, context -> new PylonRenderer());
        BarelyCoreClient.tick(PylonArcs::tick);
        BarelyCoreClient.tick(StructureArcs::tick);
        BarelyCoreClient.tick(StructureSections::tick);
        GuideBookItem.opener = () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new GuideScreen());
        com.itmecasey.arc_energy.multiblock.ControllerBlock.blueprintOpener =
                controller -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new BlueprintScreen(controller));
    }
}
