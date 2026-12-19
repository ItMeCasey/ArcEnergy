package com.itmecasey.arc_energy.compat.rei;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.compat.ViewerRecipes;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** REI plugin registering Pulverizing, Refining, Infusing, and Arc Reactor displays. */
@REIPluginClient
public class ArcReiPlugin implements REIClientPlugin {
    private static final CategoryIdentifier<MachineDisplay> PULV_ID = CategoryIdentifier.of(ViewerRecipes.PULVERIZING);
    private static final CategoryIdentifier<MachineDisplay> REF_ID = CategoryIdentifier.of(ViewerRecipes.REFINING);
    private static final CategoryIdentifier<InfusingDisplay> INF_ID = CategoryIdentifier.of(ViewerRecipes.INFUSING);
    private static final CategoryIdentifier<ReactorDisplay> REACT_ID = CategoryIdentifier.of(ViewerRecipes.REACTOR_FUEL);

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new MachineCategory(PULV_ID, "jei.arc_energy.pulverizing", "arc_pulverizer", false));
        registry.configure(PULV_ID, c -> c.addWorkstations(EntryStacks.of(ModContent.blocks().get("arc_pulverizer"))));

        registry.add(new MachineCategory(REF_ID, "jei.arc_energy.refining", "resonance_refiner", true));
        registry.configure(REF_ID, c -> c.addWorkstations(EntryStacks.of(ModContent.blocks().get("resonance_refiner"))));

        registry.add(new InfusingCategory());
        registry.configure(INF_ID, c -> c.addWorkstations(EntryStacks.of(ModContent.blocks().get("arc_infuser"))));

        registry.add(new ReactorCategory());
        registry.configure(REACT_ID, c -> c.addWorkstations(EntryStacks.of(ModContent.blocks().get("reactor_controller"))));
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        for (ViewerRecipes.MachineEntry e : ViewerRecipes.pulverizing()) {
            registry.add(new MachineDisplay(PULV_ID, e));
        }
        for (ViewerRecipes.MachineEntry e : ViewerRecipes.refining()) {
            registry.add(new MachineDisplay(REF_ID, e));
        }
        for (ViewerRecipes.InfusingEntry e : ViewerRecipes.infusing()) {
            registry.add(new InfusingDisplay(e));
        }
        for (ViewerRecipes.ReactorEntry e : ViewerRecipes.reactorEntries()) {
            registry.add(new ReactorDisplay(e));
        }
    }

    private static <T extends BasicDisplay> DisplaySerializer<T> clientOnlySerializer(String name) {
        return DisplaySerializer.of(
                MapCodec.unit(() -> {
                    throw new UnsupportedOperationException(name + " REI displays are client-side only");
                }),
                StreamCodec.of((buf, d) -> {
                    throw new UnsupportedOperationException(name + " REI displays are client-side only");
                }, buf -> {
                    throw new UnsupportedOperationException(name + " REI displays are client-side only");
                }),
                false);
    }

    static final class MachineDisplay extends BasicDisplay {
        private static final DisplaySerializer<MachineDisplay> SERIALIZER = clientOnlySerializer("Arc Energy machine");
        private final CategoryIdentifier<MachineDisplay> category;
        final ViewerRecipes.MachineEntry entry;

        MachineDisplay(CategoryIdentifier<MachineDisplay> category, ViewerRecipes.MachineEntry entry) {
            super(entry.inputs().stream().map(EntryIngredients::ofItemStacks).toList(),
                    List.of(EntryIngredients.of(entry.output())), Optional.of(entry.id()));
            this.category = category;
            this.entry = entry;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return category;
        }

        @Override
        public DisplaySerializer<? extends MachineDisplay> getSerializer() {
            return SERIALIZER;
        }
    }

    static final class InfusingDisplay extends BasicDisplay {
        private static final DisplaySerializer<InfusingDisplay> SERIALIZER = clientOnlySerializer("Arc Energy infusing");
        final ViewerRecipes.InfusingEntry entry;

        InfusingDisplay(ViewerRecipes.InfusingEntry entry) {
            super(List.of(EntryIngredients.ofItemStacks(entry.infuseStacks()), EntryIngredients.ofItemStacks(entry.base())),
                    List.of(EntryIngredients.of(entry.output())), Optional.of(entry.id()));
            this.entry = entry;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return INF_ID;
        }

        @Override
        public DisplaySerializer<? extends InfusingDisplay> getSerializer() {
            return SERIALIZER;
        }
    }

    static final class ReactorDisplay extends BasicDisplay {
        private static final DisplaySerializer<ReactorDisplay> SERIALIZER = clientOnlySerializer("Arc Energy reactor");
        final ViewerRecipes.ReactorEntry entry;

        ReactorDisplay(ViewerRecipes.ReactorEntry entry) {
            super(List.of(
                    EntryIngredients.of(entry.fuel()),
                    entry.catalyst().isEmpty() ? EntryIngredient.empty() : EntryIngredients.of(entry.catalyst())),
                    List.of(EntryIngredients.of(entry.output())), Optional.of(entry.id()));
            this.entry = entry;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return REACT_ID;
        }

        @Override
        public DisplaySerializer<? extends ReactorDisplay> getSerializer() {
            return SERIALIZER;
        }
    }

    private static final class MachineCategory implements DisplayCategory<MachineDisplay> {
        private final CategoryIdentifier<MachineDisplay> id;
        private final String titleKey;
        private final String stationId;
        private final boolean refining;

        MachineCategory(CategoryIdentifier<MachineDisplay> id, String titleKey, String stationId, boolean refining) {
            this.id = id;
            this.titleKey = titleKey;
            this.stationId = stationId;
            this.refining = refining;
        }

        @Override
        public CategoryIdentifier<? extends MachineDisplay> getCategoryIdentifier() {
            return id;
        }

        @Override
        public Component getTitle() {
            return Component.translatable(titleKey);
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(ModContent.blocks().get(stationId));
        }

        @Override
        public int getDisplayWidth(MachineDisplay display) {
            return (refining ? ViewerRecipes.REF_W : ViewerRecipes.PULV_W) + 8;
        }

        @Override
        public int getDisplayHeight() {
            return (refining ? ViewerRecipes.REF_H : ViewerRecipes.PULV_H) + 8;
        }

        @Override
        public List<Widget> setupDisplay(MachineDisplay display, Rectangle bounds) {
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            int ox = bounds.x + 4;
            int oy = bounds.y + 4;
            List<EntryIngredient> inputs = display.getInputEntries();
            if (refining) {
                widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.REF_IN0_X, oy + ViewerRecipes.REF_IN0_Y))
                        .entries(inputs.get(0)).markInput());
                widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.REF_IN1_X, oy + ViewerRecipes.REF_IN1_Y))
                        .entries(inputs.get(1)).markInput());
                widgets.add(Widgets.createArrow(new Point(ox + ViewerRecipes.REF_ARROW_X, oy + ViewerRecipes.REF_OUT_Y)));
                widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.REF_OUT_X, oy + ViewerRecipes.REF_OUT_Y))
                        .entries(display.getOutputEntries().get(0)).markOutput());
            } else {
                widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.PULV_IN_X, oy + ViewerRecipes.PULV_IN_Y))
                        .entries(inputs.get(0)).markInput());
                widgets.add(Widgets.createArrow(new Point(ox + ViewerRecipes.PULV_ARROW_X, oy + ViewerRecipes.PULV_OUT_Y)));
                widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.PULV_OUT_X, oy + ViewerRecipes.PULV_OUT_Y))
                        .entries(display.getOutputEntries().get(0)).markOutput());
            }
            Component line = Component.translatable("jei.arc_energy.energy_time",
                    ViewerRecipes.formatFe(display.entry.energy()), ViewerRecipes.formatSeconds(display.entry.time()));
            widgets.add(Widgets.createLabel(new Point(ox + 8, oy + 28), line).leftAligned().noShadow().color(0xFF404040, 0xFFCCCCCC));
            return widgets;
        }
    }

    private static final class InfusingCategory implements DisplayCategory<InfusingDisplay> {
        @Override
        public CategoryIdentifier<? extends InfusingDisplay> getCategoryIdentifier() {
            return INF_ID;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.arc_energy.infusing");
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(ModContent.blocks().get("arc_infuser"));
        }

        @Override
        public int getDisplayWidth(InfusingDisplay display) {
            return ViewerRecipes.INF_W + 8;
        }

        @Override
        public int getDisplayHeight() {
            return ViewerRecipes.INF_H + 8;
        }

        @Override
        public List<Widget> setupDisplay(InfusingDisplay display, Rectangle bounds) {
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            int ox = bounds.x + 4;
            int oy = bounds.y + 4;
            ViewerRecipes.InfusingEntry e = display.entry;
            Infusion type = Infusion.byId(e.infuse());
            widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.INF_IN0_X, oy + ViewerRecipes.INF_IN0_Y))
                    .entries(display.getInputEntries().get(0)).markInput());
            int bx = ox + ViewerRecipes.INF_BAR_X;
            int by = oy + ViewerRecipes.INF_BAR_Y;
            int bw = ViewerRecipes.INF_BAR_W;
            int bh = ViewerRecipes.INF_BAR_H;
            int fillH = Math.max(2, Math.min(bh, Math.round(bh * (float) e.amount() / Infusion.CAPACITY)));
            widgets.add(Widgets.createFilledRectangle(new Rectangle(bx - 1, by - 1, bw + 2, bh + 2), 0xFF20242A));
            widgets.add(Widgets.createFilledRectangle(new Rectangle(bx, by, bw, bh), 0xFF14181C));
            widgets.add(Widgets.createFilledRectangle(new Rectangle(bx, by + bh - fillH, bw, fillH), type.color));
            widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.INF_IN1_X, oy + ViewerRecipes.INF_IN1_Y))
                    .entries(display.getInputEntries().get(1)).markInput());
            widgets.add(Widgets.createArrow(new Point(ox + ViewerRecipes.INF_ARROW_X, oy + ViewerRecipes.INF_OUT_Y)));
            widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.INF_OUT_X, oy + ViewerRecipes.INF_OUT_Y))
                    .entries(display.getOutputEntries().get(0)).markOutput());

            Component name = Component.translatable("gui.arc_energy.infusion." + type.id);
            Component line1 = Component.translatable("jei.arc_energy.infuse_info",
                    e.amount(), name, ViewerRecipes.formatFe(e.energy()));
            Component line2 = Component.translatable("jei.arc_energy.infuse_yield",
                    type.yieldMb, ViewerRecipes.formatSeconds(e.time()));
            widgets.add(Widgets.createLabel(new Point(ox + 8, oy + 28), line1).leftAligned().noShadow().color(0xFF404040, 0xFFCCCCCC));
            widgets.add(Widgets.createLabel(new Point(ox + 8, oy + 39), line2).leftAligned().noShadow().color(0xFF606060, 0xFF9EA6B2));
            return widgets;
        }
    }

    private static final class ReactorCategory implements DisplayCategory<ReactorDisplay> {
        @Override
        public CategoryIdentifier<? extends ReactorDisplay> getCategoryIdentifier() {
            return REACT_ID;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.arc_energy.reactor_fuel");
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(ModContent.blocks().get("reactor_controller"));
        }

        @Override
        public int getDisplayWidth(ReactorDisplay display) {
            return ViewerRecipes.REACT_W + 8;
        }

        @Override
        public int getDisplayHeight() {
            return ViewerRecipes.REACT_H + 8;
        }

        @Override
        public List<Widget> setupDisplay(ReactorDisplay display, Rectangle bounds) {
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            int ox = bounds.x + 4;
            int oy = bounds.y + 4;
            widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.REACT_IN0_X, oy + ViewerRecipes.REACT_IN0_Y))
                    .entries(display.getInputEntries().get(0)).markInput());
            widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.REACT_IN1_X, oy + ViewerRecipes.REACT_IN1_Y))
                    .entries(display.getInputEntries().get(1)).markInput());
            widgets.add(Widgets.createArrow(new Point(ox + ViewerRecipes.REACT_ARROW_X, oy + ViewerRecipes.REACT_OUT_Y)));
            widgets.add(Widgets.createSlot(new Point(ox + ViewerRecipes.REACT_OUT_X, oy + ViewerRecipes.REACT_OUT_Y))
                    .entries(display.getOutputEntries().get(0)).markOutput());
            widgets.add(Widgets.createLabel(new Point(ox + 8, oy + 28), Component.translatable(display.entry.line1Key()))
                    .leftAligned().noShadow().color(0xFF404040, 0xFFCCCCCC));
            widgets.add(Widgets.createLabel(new Point(ox + 8, oy + 39), Component.translatable(display.entry.line2Key()))
                    .leftAligned().noShadow().color(0xFF606060, 0xFF9EA6B2));
            return widgets;
        }
    }
}
