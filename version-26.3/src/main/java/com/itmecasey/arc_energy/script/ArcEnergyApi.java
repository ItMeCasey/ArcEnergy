package com.itmecasey.arc_energy.script;

import com.itmecasey.arc_energy.Config;
import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.machine.InfuserBlockEntity;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.itmecasey.arc_energy.recipe.InfusingRecipe;
import com.itmecasey.arc_energy.recipe.MachineRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** The {@code ArcEnergy} object scripts get: events, block reads, config, infusions, and recipe summaries. */
public final class ArcEnergyApi {
    private static volatile MinecraftServer server;
    private final String type;

    public ArcEnergyApi(String type) {
        this.type = type;
    }

    public static void attach(MinecraftServer current) {
        server = current;
    }

    /** Names of all events accepted by {@link #on}. */
    public List<String> events() {
        return ScriptEvents.NAMES;
    }

    /** Listens for "form", "link" or "process". */
    public boolean on(String event, Consumer<Map<String, Object>> listener) {
        return ScriptEvents.on(type, event, listener);
    }

    /** Removes all listeners registered by this script scope/type. */
    public void clearListeners() {
        ScriptEvents.clear(type);
    }

    /** Reads a config setting by key, or returns null for unknown keys. */
    public Object config(String key) {
        if (key == null) {
            return null;
        }
        return switch (key) {
            case "min_size" -> Config.minSize.get();
            case "max_size" -> Config.maxSize.get();
            case "max_width" -> Config.maxWidth.get();
            case "max_height" -> Config.maxHeight.get();
            case "max_depth" -> Config.maxDepth.get();
            case "validation_blocks_per_tick" -> Config.blocksPerTick.get();
            case "overheat" -> Config.overheat.get().name();
            case "reduced_effects" -> Config.reducedEffects();
            default -> null;
        };
    }

    /** Lists all internal infusion types accepted by the Arc Infuser. */
    public List<Map<String, Object>> infusions() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Infusion inf : Infusion.values()) {
            if (inf == Infusion.NONE) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", inf.id);
            row.put("item", "arc_energy:" + inf.itemId);
            row.put("yieldMb", inf.yieldMb);
            out.add(row);
        }
        return out;
    }

    /** Lists loaded recipes for "pulverizing", "refining", or "infusing". */
    public List<Map<String, Object>> recipes(String recipeType) {
        MinecraftServer current = server;
        if (current == null || recipeType == null) {
            return List.of();
        }
        return switch (recipeType) {
            case "pulverizing" -> current.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == ModContent.PULVERIZING && h.value() instanceof MachineRecipe)
                    .sorted(Comparator.comparing(h -> h.id().identifier().toString()))
                    .map(h -> summarizeMachine(h.id().identifier().toString(), (MachineRecipe) h.value()))
                    .toList();
            case "refining" -> current.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == ModContent.REFINING && h.value() instanceof MachineRecipe)
                    .sorted(Comparator.comparing(h -> h.id().identifier().toString()))
                    .map(h -> summarizeMachine(h.id().identifier().toString(), (MachineRecipe) h.value()))
                    .toList();
            case "infusing" -> current.getRecipeManager().getRecipes().stream()
                    .filter(h -> h.value().getType() == ModContent.INFUSING && h.value() instanceof InfusingRecipe)
                    .sorted(Comparator.comparing(h -> h.id().identifier().toString()))
                    .map(h -> summarizeInfusing(h.id().identifier().toString(), (InfusingRecipe) h.value()))
                    .toList();
            default -> List.of();
        };
    }

    private static Map<String, Object> summarizeMachine(String id, MachineRecipe r) {
        ItemStack stack = r.result().create();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("output", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        row.put("count", stack.getCount());
        row.put("energy", r.energy());
        row.put("time", r.time());
        return row;
    }

    private static Map<String, Object> summarizeInfusing(String id, InfusingRecipe r) {
        ItemStack stack = r.result().create();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("infuse", r.infuse());
        row.put("amount", r.amount());
        row.put("output", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        row.put("count", stack.getCount());
        row.put("energy", r.energy());
        row.put("time", r.time());
        return row;
    }

    /** kind, energy, capacity, rate, and block-specific state of the Arc Energy block at a position, or null. */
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
                } else if (entity instanceof InfuserBlockEntity inf) {
                    out.put("infusion", inf.infusion().id);
                    out.put("infusionAmount", inf.infuseAmount());
                    out.put("infusionCapacity", Infusion.CAPACITY);
                } else if (entity instanceof ControllerBlockEntity ctrl) {
                    out.put("formed", ctrl.formed());
                    out.put("running", ctrl.running());
                    out.put("status", ctrl.status());
                    out.put("buses", ctrl.buses().size());
                    if (ctrl.formed()) {
                        BlockPos min = ctrl.min();
                        BlockPos max = ctrl.max();
                        out.put("size", List.of(
                                max.getX() - min.getX() + 1,
                                max.getY() - min.getY() + 1,
                                max.getZ() - min.getZ() + 1));
                    }
                }
                return out;
            }
        }
        return null;
    }
}
