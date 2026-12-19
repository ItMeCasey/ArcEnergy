package com.itmecasey.arc_energy.compat.jei;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.arc_energy.compat.ViewerRecipes;
import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * JEI plugin registering Pulverizing, Refining, Infusing, and Arc Reactor pages, plus keeping
 * the runtime reference so the guide book can open recipes. Skips registration when BEI is loaded
 * so BEI uses our native {@code ArcBeiPlugin} without duplicate categories.
 */
@JeiPlugin
public class ArcJeiPlugin implements IModPlugin {
    private static final IRecipeType<ViewerRecipes.MachineEntry> PULV_TYPE =
            IRecipeType.create(ViewerRecipes.PULVERIZING, ViewerRecipes.MachineEntry.class);
    private static final IRecipeType<ViewerRecipes.MachineEntry> REF_TYPE =
            IRecipeType.create(ViewerRecipes.REFINING, ViewerRecipes.MachineEntry.class);
    private static final IRecipeType<ViewerRecipes.InfusingEntry> INF_TYPE =
            IRecipeType.create(ViewerRecipes.INFUSING, ViewerRecipes.InfusingEntry.class);
    private static final IRecipeType<ViewerRecipes.ReactorEntry> REACT_TYPE =
            IRecipeType.create(ViewerRecipes.REACTOR_FUEL, ViewerRecipes.ReactorEntry.class);

    private static IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(ModInfo.ID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        if (BarelyCoreMods.isLoaded("bei")) {
            return;
        }
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new MachineCategory(gui, PULV_TYPE, "jei.arc_energy.pulverizing", "arc_pulverizer", false),
                new MachineCategory(gui, REF_TYPE, "jei.arc_energy.refining", "resonance_refiner", true),
                new InfusingCategory(gui),
                new ReactorCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (BarelyCoreMods.isLoaded("bei")) {
            return;
        }
        registration.addRecipes(PULV_TYPE, ViewerRecipes.pulverizing());
        registration.addRecipes(REF_TYPE, ViewerRecipes.refining());
        registration.addRecipes(INF_TYPE, ViewerRecipes.infusing());
        registration.addRecipes(REACT_TYPE, ViewerRecipes.reactorEntries());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (BarelyCoreMods.isLoaded("bei")) {
            return;
        }
        registration.addCraftingStation(PULV_TYPE, ModContent.blocks().get("arc_pulverizer"));
        registration.addCraftingStation(REF_TYPE, ModContent.blocks().get("resonance_refiner"));
        registration.addCraftingStation(INF_TYPE, ModContent.blocks().get("arc_infuser"));
        registration.addCraftingStation(REACT_TYPE, ModContent.blocks().get("reactor_controller"));
    }

    public static void show(ItemStack stack, boolean uses) {
        if (runtime != null) {
            runtime.getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory()
                    .createFocus(uses ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, stack));
        }
    }

    private static final class MachineCategory implements IRecipeCategory<ViewerRecipes.MachineEntry> {
        private final IRecipeType<ViewerRecipes.MachineEntry> type;
        private final String titleKey;
        private final IDrawable icon;
        private final boolean refining;

        MachineCategory(IGuiHelper gui, IRecipeType<ViewerRecipes.MachineEntry> type, String titleKey, String stationId, boolean refining) {
            this.type = type;
            this.titleKey = titleKey;
            this.icon = gui.createDrawableItemLike(ModContent.blocks().get(stationId));
            this.refining = refining;
        }

        @Override
        public IRecipeType<ViewerRecipes.MachineEntry> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return Component.translatable(titleKey);
        }

        @Override
        public int getWidth() {
            return refining ? ViewerRecipes.REF_W : ViewerRecipes.PULV_W;
        }

        @Override
        public int getHeight() {
            return refining ? ViewerRecipes.REF_H : ViewerRecipes.PULV_H;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ViewerRecipes.MachineEntry e, IFocusGroup focuses) {
            if (refining) {
                builder.addInputSlot(ViewerRecipes.REF_IN0_X + 1, ViewerRecipes.REF_IN0_Y + 1).setStandardSlotBackground().addItemStacks(e.inputs().get(0));
                builder.addInputSlot(ViewerRecipes.REF_IN1_X + 1, ViewerRecipes.REF_IN1_Y + 1).setStandardSlotBackground().addItemStacks(e.inputs().get(1));
                builder.addOutputSlot(ViewerRecipes.REF_OUT_X + 1, ViewerRecipes.REF_OUT_Y + 1).setStandardSlotBackground().add(e.output());
            } else {
                builder.addInputSlot(ViewerRecipes.PULV_IN_X + 1, ViewerRecipes.PULV_IN_Y + 1).setStandardSlotBackground().addItemStacks(e.inputs().get(0));
                builder.addOutputSlot(ViewerRecipes.PULV_OUT_X + 1, ViewerRecipes.PULV_OUT_Y + 1).setStandardSlotBackground().add(e.output());
            }
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, ViewerRecipes.MachineEntry e, IFocusGroup focuses) {
            int ax = refining ? ViewerRecipes.REF_ARROW_X : ViewerRecipes.PULV_ARROW_X;
            int oy = refining ? ViewerRecipes.REF_OUT_Y : ViewerRecipes.PULV_OUT_Y;
            builder.addRecipeArrowWidget().setPosition(ax - 2, oy);
        }

        @Override
        public void draw(ViewerRecipes.MachineEntry e, IRecipeSlotsView view, GuiGraphicsExtractor g, double mouseX, double mouseY) {
            Font font = Minecraft.getInstance().font;
            String line = Component.translatable("jei.arc_energy.energy_time",
                    ViewerRecipes.formatFe(e.energy()), ViewerRecipes.formatSeconds(e.time())).getString();
            g.text(font, line, 8, 28, 0xFF404040, false);
        }

        @Override
        public Identifier getIdentifier(ViewerRecipes.MachineEntry e) {
            return e.id();
        }
    }

    private static final class InfusingCategory implements IRecipeCategory<ViewerRecipes.InfusingEntry> {
        private final IDrawable icon;

        InfusingCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemLike(ModContent.blocks().get("arc_infuser"));
        }

        @Override
        public IRecipeType<ViewerRecipes.InfusingEntry> getRecipeType() {
            return INF_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.arc_energy.infusing");
        }

        @Override
        public int getWidth() {
            return ViewerRecipes.INF_W;
        }

        @Override
        public int getHeight() {
            return ViewerRecipes.INF_H;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ViewerRecipes.InfusingEntry e, IFocusGroup focuses) {
            builder.addInputSlot(ViewerRecipes.INF_IN0_X + 1, ViewerRecipes.INF_IN0_Y + 1).setStandardSlotBackground().addItemStacks(e.infuseStacks());
            builder.addInputSlot(ViewerRecipes.INF_IN1_X + 1, ViewerRecipes.INF_IN1_Y + 1).setStandardSlotBackground().addItemStacks(e.base());
            builder.addOutputSlot(ViewerRecipes.INF_OUT_X + 1, ViewerRecipes.INF_OUT_Y + 1).setStandardSlotBackground().add(e.output());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, ViewerRecipes.InfusingEntry e, IFocusGroup focuses) {
            builder.addRecipeArrowWidget().setPosition(ViewerRecipes.INF_ARROW_X - 2, ViewerRecipes.INF_OUT_Y);
        }

        @Override
        public void draw(ViewerRecipes.InfusingEntry e, IRecipeSlotsView view, GuiGraphicsExtractor g, double mouseX, double mouseY) {
            Infusion type = Infusion.byId(e.infuse());
            int bx = ViewerRecipes.INF_BAR_X;
            int by = ViewerRecipes.INF_BAR_Y;
            int bw = ViewerRecipes.INF_BAR_W;
            int bh = ViewerRecipes.INF_BAR_H;
            g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF20242A);
            g.fill(bx, by, bx + bw, by + bh, 0xFF14181C);
            int fillH = Math.max(2, Math.min(bh, Math.round(bh * (float) e.amount() / Infusion.CAPACITY)));
            g.fill(bx, by + bh - fillH, bx + bw, by + bh, type.color);

            Font font = Minecraft.getInstance().font;
            String name = Component.translatable("gui.arc_energy.infusion." + type.id).getString();
            String line1 = Component.translatable("jei.arc_energy.infuse_info",
                    e.amount(), name, ViewerRecipes.formatFe(e.energy())).getString();
            String line2 = Component.translatable("jei.arc_energy.infuse_yield",
                    type.yieldMb, ViewerRecipes.formatSeconds(e.time())).getString();
            g.text(font, line1, 8, 28, 0xFF404040, false);
            g.text(font, line2, 8, 39, 0xFF606060, false);
        }

        @Override
        public Identifier getIdentifier(ViewerRecipes.InfusingEntry e) {
            return e.id();
        }
    }

    private static final class ReactorCategory implements IRecipeCategory<ViewerRecipes.ReactorEntry> {
        private final IDrawable icon;

        ReactorCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemLike(ModContent.blocks().get("reactor_controller"));
        }

        @Override
        public IRecipeType<ViewerRecipes.ReactorEntry> getRecipeType() {
            return REACT_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.arc_energy.reactor_fuel");
        }

        @Override
        public int getWidth() {
            return ViewerRecipes.REACT_W;
        }

        @Override
        public int getHeight() {
            return ViewerRecipes.REACT_H;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ViewerRecipes.ReactorEntry e, IFocusGroup focuses) {
            builder.addInputSlot(ViewerRecipes.REACT_IN0_X + 1, ViewerRecipes.REACT_IN0_Y + 1).setStandardSlotBackground().add(e.fuel());
            var cat = builder.addInputSlot(ViewerRecipes.REACT_IN1_X + 1, ViewerRecipes.REACT_IN1_Y + 1).setStandardSlotBackground();
            if (!e.catalyst().isEmpty()) {
                cat.add(e.catalyst());
            }
            builder.addOutputSlot(ViewerRecipes.REACT_OUT_X + 1, ViewerRecipes.REACT_OUT_Y + 1).setStandardSlotBackground().add(e.output());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, ViewerRecipes.ReactorEntry e, IFocusGroup focuses) {
            builder.addRecipeArrowWidget().setPosition(ViewerRecipes.REACT_ARROW_X - 2, ViewerRecipes.REACT_OUT_Y);
        }

        @Override
        public void draw(ViewerRecipes.ReactorEntry e, IRecipeSlotsView view, GuiGraphicsExtractor g, double mouseX, double mouseY) {
            Font font = Minecraft.getInstance().font;
            g.text(font, Component.translatable(e.line1Key()).getString(), 8, 28, 0xFF404040, false);
            g.text(font, Component.translatable(e.line2Key()).getString(), 8, 39, 0xFF606060, false);
        }

        @Override
        public Identifier getIdentifier(ViewerRecipes.ReactorEntry e) {
            return e.id();
        }
    }
}
