package com.itmecasey.arc_energy.compat;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.arc_energy.recipe.InfusingRecipe;
import com.itmecasey.arc_energy.recipe.MachineRecipe;
import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import java.util.Comparator;
import java.util.List;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Shared recipe data and card layout for BEI, JEI, and REI.
 * Static identifiers only use {@link ModInfo#ID} so plugin discovery never touches registries early.
 */
public final class ViewerRecipes {
    public static final Identifier PULVERIZING = Identifier.fromNamespaceAndPath(ModInfo.ID, "pulverizing");
    public static final Identifier REFINING = Identifier.fromNamespaceAndPath(ModInfo.ID, "refining");
    public static final Identifier INFUSING = Identifier.fromNamespaceAndPath(ModInfo.ID, "infusing");
    public static final Identifier REACTOR_FUEL = Identifier.fromNamespaceAndPath(ModInfo.ID, "reactor_fuel");

    // Shared card dimensions and slot positions (BEI / JEI / REI).
    public static final int PULV_W = 148, PULV_H = 40;
    public static final int PULV_IN_X = 18, PULV_IN_Y = 6, PULV_ARROW_X = 50, PULV_ARROW_Y = 14, PULV_OUT_X = 96, PULV_OUT_Y = 6;

    public static final int REF_W = 148, REF_H = 40;
    public static final int REF_IN0_X = 10, REF_IN0_Y = 6, REF_IN1_X = 32, REF_IN1_Y = 6, REF_ARROW_X = 60, REF_ARROW_Y = 14, REF_OUT_X = 102, REF_OUT_Y = 6;

    public static final int INF_W = 166, INF_H = 50;
    public static final int INF_IN0_X = 8, INF_IN0_Y = 6, INF_BAR_X = 29, INF_BAR_Y = 6, INF_BAR_W = 7, INF_BAR_H = 18;
    public static final int INF_IN1_X = 42, INF_IN1_Y = 6, INF_ARROW_X = 70, INF_ARROW_Y = 14, INF_OUT_X = 112, INF_OUT_Y = 6;

    public static final int REACT_W = 200, REACT_H = 52;
    public static final int REACT_IN0_X = 10, REACT_IN0_Y = 6, REACT_IN1_X = 32, REACT_IN1_Y = 6, REACT_ARROW_X = 60, REACT_ARROW_Y = 14, REACT_OUT_X = 102, REACT_OUT_Y = 6;

    public record MachineEntry(Identifier id, List<List<ItemStack>> inputs, ItemStack output, int energy, int time) {
    }

    public record InfusingEntry(Identifier id, String infuse, int amount, List<ItemStack> base, ItemStack output, int energy, int time) {
        public List<ItemStack> infuseStacks() {
            Infusion type = Infusion.byId(infuse);
            if (type == Infusion.NONE) {
                return List.of();
            }
            var item = ModContent.items().get(type.itemId);
            return item == null ? List.of() : List.of(new ItemStack(item));
        }
    }

    public record ReactorEntry(Identifier id, ItemStack fuel, ItemStack catalyst, ItemStack output, String line1Key, String line2Key) {
    }

    private static volatile List<MachineEntry> pulverizing = List.of();
    private static volatile List<MachineEntry> refining = List.of();
    private static volatile List<InfusingEntry> infusing = List.of();

    private ViewerRecipes() {
    }

    public static void set(List<MachineEntry> pulv, List<MachineEntry> ref, List<InfusingEntry> inf) {
        pulverizing = List.copyOf(pulv);
        refining = List.copyOf(ref);
        infusing = List.copyOf(inf);
        if (BarelyCoreMods.isLoaded("bei")) {
            try {
                Class.forName("com.itmecasey.bei.index.RecipeIndex").getMethod("refreshVanilla").invoke(null);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Older or headless BEI builds may not expose refreshVanilla.
            }
        }
    }

    public static List<MachineEntry> collectPulverizing(MinecraftServer server) {
        return server.getRecipeManager().getRecipes().stream()
                .filter(h -> h.value().getType() == ModContent.PULVERIZING && h.value() instanceof MachineRecipe)
                .sorted(Comparator.comparing(h -> h.id().identifier().toString()))
                .map(h -> {
                    MachineRecipe r = (MachineRecipe) h.value();
                    return new MachineEntry(h.id().identifier(), expand(r.ingredients()), r.result().create(), r.energy(), r.time());
                })
                .toList();
    }

    public static List<MachineEntry> collectRefining(MinecraftServer server) {
        return server.getRecipeManager().getRecipes().stream()
                .filter(h -> h.value().getType() == ModContent.REFINING && h.value() instanceof MachineRecipe)
                .sorted(Comparator.comparing(h -> h.id().identifier().toString()))
                .map(h -> {
                    MachineRecipe r = (MachineRecipe) h.value();
                    return new MachineEntry(h.id().identifier(), expand(r.ingredients()), r.result().create(), r.energy(), r.time());
                })
                .toList();
    }

    public static List<InfusingEntry> collectInfusing(MinecraftServer server) {
        return server.getRecipeManager().getRecipes().stream()
                .filter(h -> h.value().getType() == ModContent.INFUSING && h.value() instanceof InfusingRecipe)
                .sorted(Comparator.comparing(h -> h.id().identifier().toString()))
                .map(h -> {
                    InfusingRecipe r = (InfusingRecipe) h.value();
                    List<ItemStack> base = r.base().items().map(item -> new ItemStack(item.value())).toList();
                    return new InfusingEntry(h.id().identifier(), r.infuse(), r.amount(), base, r.result().create(), r.energy(), r.time());
                })
                .toList();
    }

    private static List<List<ItemStack>> expand(List<Ingredient> ingredients) {
        return ingredients.stream()
                .map(ing -> ing.items().map(item -> new ItemStack(item.value())).toList())
                .toList();
    }

    public static List<MachineEntry> pulverizing() {
        List<MachineEntry> cached = pulverizing;
        if (cached.isEmpty()) {
            MinecraftServer server = ViewerRecipesClient.singleplayerServer();
            if (server != null) {
                cached = collectPulverizing(server);
                pulverizing = cached;
            }
        }
        return cached;
    }

    public static List<MachineEntry> refining() {
        List<MachineEntry> cached = refining;
        if (cached.isEmpty()) {
            MinecraftServer server = ViewerRecipesClient.singleplayerServer();
            if (server != null) {
                cached = collectRefining(server);
                refining = cached;
            }
        }
        return cached;
    }

    public static List<InfusingEntry> infusing() {
        List<InfusingEntry> cached = infusing;
        if (cached.isEmpty()) {
            MinecraftServer server = ViewerRecipesClient.singleplayerServer();
            if (server != null) {
                cached = collectInfusing(server);
                infusing = cached;
            }
        }
        return cached;
    }

    public static List<ReactorEntry> reactorEntries() {
        ItemStack rod = new ItemStack(ModContent.items().get("charged_arc_fuel_rod"));
        ItemStack slag = new ItemStack(ModContent.items().get("depleted_resonance_slag"));
        ItemStack voltite = new ItemStack(ModContent.items().get("voltite_crystal"));
        ItemStack heliox = new ItemStack(ModContent.items().get("heliox_prism"));
        return List.of(
                new ReactorEntry(Identifier.fromNamespaceAndPath(ModInfo.ID, "reactor_fuel/rod"),
                        rod.copy(), ItemStack.EMPTY, slag.copy(),
                        "jei.arc_energy.reactor.rod.1", "jei.arc_energy.reactor.rod.2"),
                new ReactorEntry(Identifier.fromNamespaceAndPath(ModInfo.ID, "reactor_fuel/voltite"),
                        rod.copy(), voltite, slag.copy(),
                        "jei.arc_energy.reactor.voltite.1", "jei.arc_energy.reactor.voltite.2"),
                new ReactorEntry(Identifier.fromNamespaceAndPath(ModInfo.ID, "reactor_fuel/heliox"),
                        rod.copy(), heliox, slag.copy(),
                        "jei.arc_energy.reactor.heliox.1", "jei.arc_energy.reactor.heliox.2"));
    }

    public static String formatFe(int fe) {
        if (fe >= 1_000_000) {
            return String.format("%.1fM", fe / 1_000_000.0);
        }
        if (fe >= 1_000) {
            return (fe % 1_000 == 0) ? (fe / 1_000) + "k" : String.format("%.1fk", fe / 1_000.0);
        }
        return Integer.toString(fe);
    }

    public static String formatSeconds(int ticks) {
        return String.format("%.1f", ticks / 20.0);
    }
}
