package com.itmecasey.arc_energy.script;

import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** The {@code ArcEnergy} object scripts get: events and reads. */
public final class ArcEnergyApi {
    private static volatile MinecraftServer server;
    private final String type;

    public ArcEnergyApi(String type) {
        this.type = type;
    }

    public static void attach(MinecraftServer current) {
        server = current;
    }

    /** Listens for "form", "link" or "process". */
    public boolean on(String event, Consumer<Map<String, Object>> listener) {
        return ScriptEvents.on(type, event, listener);
    }

    /** kind, energy, capacity and rate of the Arc Energy block at a position, or null. */
    public Map<String, Object> read(String dimension, int x, int y, int z) {
        MinecraftServer current = server;
        if (current == null) {
            return null;
        }
        BlockPos pos = new BlockPos(x, y, z);
        for (ServerLevel level : current.getAllLevels()) {
            if (level.dimension().identifier().toString().equals(dimension) && level.isLoaded(pos)
                    && level.getBlockEntity(pos) instanceof ArcBlockEntity entity) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("kind", entity.kind.block);
                out.put("energy", entity.energy());
                out.put("capacity", entity.capacity());
                out.put("rate", entity.rate());
                if (entity instanceof PylonBlockEntity pylon) {
                    out.put("range", pylon.range());
                    out.put("links", pylon.links().size());
                }
                return out;
            }
        }
        return null;
    }
}
