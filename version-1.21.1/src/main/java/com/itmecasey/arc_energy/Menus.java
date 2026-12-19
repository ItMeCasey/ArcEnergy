package com.itmecasey.arc_energy;

import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.menu.ArcMenu;
import com.itmecasey.barelycore.api.menu.BarelyCoreMenu;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public final class Menus {
    public static final Map<Kind, BarelyCoreMenu<ArcMenu, BlockPos>> ALL = new EnumMap<>(Kind.class);

    private Menus() {
    }

    static void register() {
        for (Kind kind : Kind.values()) {
            ALL.put(kind, BarelyCoreMenu.register(ModInfo.ID, kind.block, BlockPos.STREAM_CODEC, (id, inventory, pos) -> new ArcMenu(kind, id, inventory)));
        }
    }

    public static void open(ServerPlayer player, ArcBlockEntity entity) {
        ALL.get(entity.kind).open(player, entity.getDisplayName(), entity.getBlockPos(), (id, inventory, opener) -> entity.createMenu(id, inventory));
    }
}
