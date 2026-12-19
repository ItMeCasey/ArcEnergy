package com.itmecasey.arc_energy.compat.bei;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.compat.ViewerRecipes;
import com.itmecasey.bei.api.BeiPlugin;
import com.itmecasey.bei.api.CardPainter;
import com.itmecasey.bei.api.CustomRecipe;
import com.itmecasey.bei.api.IBeiPlugin;
import com.itmecasey.bei.api.ICategoryRegistration;
import com.itmecasey.bei.api.IRecipeRegistration;
import com.itmecasey.bei.api.RecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** BEI plugin registering Pulverizing, Refining, Infusing, and Arc Reactor pages. */
@BeiPlugin
public class ArcBeiPlugin implements IBeiPlugin {
    private RecipeCategory pulverizing;
    private RecipeCategory refining;
    private RecipeCategory infusing;
    private RecipeCategory reactor;

    @Override
    public void registerCategories(ICategoryRegistration registration) {
        pulverizing = RecipeCategory.builder(ViewerRecipes.PULVERIZING)
                .title(Component.translatable("jei.arc_energy.pulverizing"))
                .station(new ItemStack(ModContent.blocks().get("arc_pulverizer")))
                .size(ViewerRecipes.PULV_W, ViewerRecipes.PULV_H)
                .input(ViewerRecipes.PULV_IN_X, ViewerRecipes.PULV_IN_Y)
                .output(ViewerRecipes.PULV_OUT_X, ViewerRecipes.PULV_OUT_Y)
                .painter(machinePainter(ViewerRecipes.PULV_ARROW_X, ViewerRecipes.PULV_ARROW_Y))
                .build();
        registration.register(pulverizing);

        refining = RecipeCategory.builder(ViewerRecipes.REFINING)
                .title(Component.translatable("jei.arc_energy.refining"))
                .station(new ItemStack(ModContent.blocks().get("resonance_refiner")))
                .size(ViewerRecipes.REF_W, ViewerRecipes.REF_H)
                .input(ViewerRecipes.REF_IN0_X, ViewerRecipes.REF_IN0_Y)
                .input(ViewerRecipes.REF_IN1_X, ViewerRecipes.REF_IN1_Y)
                .output(ViewerRecipes.REF_OUT_X, ViewerRecipes.REF_OUT_Y)
                .painter(machinePainter(ViewerRecipes.REF_ARROW_X, ViewerRecipes.REF_ARROW_Y))
                .build();
        registration.register(refining);

        infusing = RecipeCategory.builder(ViewerRecipes.INFUSING)
                .title(Component.translatable("jei.arc_energy.infusing"))
                .station(new ItemStack(ModContent.blocks().get("arc_infuser")))
                .size(ViewerRecipes.INF_W, ViewerRecipes.INF_H)
                .input(ViewerRecipes.INF_IN0_X, ViewerRecipes.INF_IN0_Y)
                .input(ViewerRecipes.INF_IN1_X, ViewerRecipes.INF_IN1_Y)
                .output(ViewerRecipes.INF_OUT_X, ViewerRecipes.INF_OUT_Y)
                .painter(new InfusingPainter())
                .build();
        registration.register(infusing);

        reactor = RecipeCategory.builder(ViewerRecipes.REACTOR_FUEL)
                .title(Component.translatable("jei.arc_energy.reactor_fuel"))
                .station(new ItemStack(ModContent.blocks().get("reactor_controller")))
                .size(ViewerRecipes.REACT_W, ViewerRecipes.REACT_H)
                .input(ViewerRecipes.REACT_IN0_X, ViewerRecipes.REACT_IN0_Y)
                .input(ViewerRecipes.REACT_IN1_X, ViewerRecipes.REACT_IN1_Y)
                .output(ViewerRecipes.REACT_OUT_X, ViewerRecipes.REACT_OUT_Y)
                .painter(new ReactorPainter())
                .build();
        registration.register(reactor);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (ViewerRecipes.MachineEntry e : ViewerRecipes.pulverizing()) {
            CustomRecipe.Builder b = CustomRecipe.builder().id(e.id().toString())
                    .input(e.inputs().get(0))
                    .output(e.output())
                    .data(e);
            registration.add(pulverizing, b.build());
        }
        for (ViewerRecipes.MachineEntry e : ViewerRecipes.refining()) {
            CustomRecipe.Builder b = CustomRecipe.builder().id(e.id().toString())
                    .input(e.inputs().get(0))
                    .input(e.inputs().get(1))
                    .output(e.output())
                    .data(e);
            registration.add(refining, b.build());
        }
        for (ViewerRecipes.InfusingEntry e : ViewerRecipes.infusing()) {
            CustomRecipe.Builder b = CustomRecipe.builder().id(e.id().toString())
                    .input(e.infuseStacks())
                    .input(e.base())
                    .output(e.output())
                    .data(e);
            registration.add(infusing, b.build());
        }
        for (ViewerRecipes.ReactorEntry e : ViewerRecipes.reactorEntries()) {
            CustomRecipe.Builder b = CustomRecipe.builder().id(e.id().toString())
                    .input(e.fuel());
            if (e.catalyst().isEmpty()) {
                b.emptyInput();
            } else {
                b.input(e.catalyst());
            }
            registration.add(reactor, b.output(e.output()).data(e).build());
        }
    }

    private static void drawArrow(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 16, y + 2, 0xFF8B8B8B);
        g.fill(x + 15, y - 3, x + 17, y + 5, 0xFF8B8B8B);
        g.fill(x + 17, y - 2, x + 18, y + 4, 0xFF8B8B8B);
        g.fill(x + 18, y - 1, x + 19, y + 3, 0xFF8B8B8B);
    }

    private static CardPainter machinePainter(int ax, int ay) {
        return (g, recipe, mx, my) -> {
            drawArrow(g, ax, ay);
            if (recipe.data() instanceof ViewerRecipes.MachineEntry e) {
                Font font = Minecraft.getInstance().font;
                String line = Component.translatable("jei.arc_energy.energy_time",
                        ViewerRecipes.formatFe(e.energy()), ViewerRecipes.formatSeconds(e.time())).getString();
                g.text(font, line, 8, 28, 0xFFCCCCCC, false);
            }
        };
    }

    private static final class InfusingPainter implements CardPainter {
        @Override
        public void paint(GuiGraphicsExtractor g, CustomRecipe recipe, int mx, int my) {
            drawArrow(g, ViewerRecipes.INF_ARROW_X, ViewerRecipes.INF_ARROW_Y);
            if (recipe.data() instanceof ViewerRecipes.InfusingEntry e) {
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
                g.text(font, line1, 8, 28, 0xFFCCCCCC, false);
                g.text(font, line2, 8, 39, 0xFF9EA6B2, false);
            }
        }
    }

    private static final class ReactorPainter implements CardPainter {
        @Override
        public void paint(GuiGraphicsExtractor g, CustomRecipe recipe, int mx, int my) {
            drawArrow(g, ViewerRecipes.REACT_ARROW_X, ViewerRecipes.REACT_ARROW_Y);
            if (recipe.data() instanceof ViewerRecipes.ReactorEntry e) {
                Font font = Minecraft.getInstance().font;
                g.text(font, Component.translatable(e.line1Key()).getString(), 8, 28, 0xFFCCCCCC, false);
                g.text(font, Component.translatable(e.line2Key()).getString(), 8, 39, 0xFF9EA6B2, false);
            }
        }
    }
}
