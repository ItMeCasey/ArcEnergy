package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.menu.ArcMenu;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.client.widget.Gauge;
import com.itmecasey.barelycore.api.client.widget.ProgressBar;
import com.itmecasey.barelycore.api.client.widget.UpgradeStrip;
import com.itmecasey.arcdriller.Augments;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The one screen of every Arc Energy block: an energy gauge, numbers, and the slots its kind has. */
public class ArcScreen extends CoreContainerScreen<ArcMenu> {
    private static final int FE_COLOR = 0xFF35D6F0;
    private static final int HEAT_COLOR = 0xFFE8742C;

    private Gauge gauge;
    private ProgressBar progress;
    private ProgressBar heat;
    private ProgressBar fuel;

    public ArcScreen(ArcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ArcMenu.WIDTH, 166);
    }

    @Override
    protected void initWidgets() {
        gauge = addRenderableWidget(new Gauge(panelLeft() + 10, panelTop() + 20, 14, 52, Component.translatable("gui.arc_energy.energy"), "FE"));
        Kind kind = menu.kind;
        if (kind.chips.length > 0) {
            java.util.List<ItemStack> icons = new java.util.ArrayList<>();
            for (String chip : kind.chips) {
                icons.add(new ItemStack(Augments.chip(chip)));
            }
            UpgradeStrip strip = new UpgradeStrip(panelLeft(), panelTop() - ArcMenu.LIFT, ArcMenu.strip(kind),
                    i -> menu.slots.get(kind.plain + i).hasItem(), icons);
            addRenderableOnly(strip);
            addExtraArea(strip::area);
        }
        if (kind == Kind.PULVERIZER || kind == Kind.REFINER) {
            progress = addRenderableWidget(new ProgressBar(panelLeft() + (kind == Kind.PULVERIZER ? 70 : 78), panelTop() + 58, 30, 6,
                    Component.translatable("gui.arc_energy.progress")));
        }
        if (kind == Kind.REACTOR) {
            heat = addRenderableWidget(new ProgressBar(panelLeft() + 34, panelTop() + 41, 100, 4, Component.translatable("gui.arc_energy.heat")));
            fuel = addRenderableWidget(new ProgressBar(panelLeft() + 34, panelTop() + 78, 100, 3, Component.translatable("gui.arc_energy.fuel")));
        }
    }

    @Override
    protected void updateWidgets() {
        long capacity = menu.capacity();
        gauge.update(capacity == 0 ? 0 : (int) (menu.energy() * 1000 / capacity), 1000, FE_COLOR);
        if (progress != null) {
            progress.update(menu.stat(1), 1000);
        }
        if (heat != null) {
            heat.update(menu.stat(0), 100);
            fuel.update(menu.stat(1), 1000);
        }
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        int x = panelLeft();
        int y = panelTop();
        int text = canvas.color(Color.TEXT);
        int muted = canvas.color(Color.TEXT_MUTED);
        canvas.text(Component.literal(format(menu.energy()) + " / " + format(menu.capacity()) + " FE"), x + 34, y + 22, text);
        canvas.text(Component.translatable("gui.arc_energy.rate", format(menu.rate())), x + 34, y + 31, muted);
        Kind kind = menu.kind;
        if (kind == Kind.REACTOR || kind == Kind.CAPACITOR) {
            int status = menu.stat(2);
            canvas.text(Component.translatable("status.arc_energy." + status), x + 34, y + (kind == Kind.REACTOR ? 47 : 42), status == 0 ? text : 0xFFE8742C);
            if (menu.stat(3) > 0) {
                canvas.text(Component.translatable("gui.arc_energy.size", menu.stat(3), menu.stat(4), menu.stat(5)), x + (kind == Kind.REACTOR ? 118 : 34),
                        y + (kind == Kind.REACTOR ? 47 : 52), muted);
            }
        }
        if (kind == Kind.PYLON) {
            canvas.text(Component.translatable("status.arc_energy." + menu.stat(2)), x + 34, y + 42, menu.stat(2) == 0 ? text : 0xFFE8742C);
            canvas.text(Component.translatable("gui.arc_energy.range", menu.stat(1)), x + 34, y + 52, muted);
            canvas.text(Component.translatable("gui.arc_energy.links", menu.stat(6), menu.stat(3)), x + 34, y + 62, muted);
        }
    }

    private static String format(long value) {
        if (value >= 1_000_000_000L) {
            return String.format("%.2fG", value / 1e9);
        }
        if (value >= 1_000_000L) {
            return String.format("%.2fM", value / 1e6);
        }
        if (value >= 10_000L) {
            return String.format("%.1fk", value / 1e3);
        }
        return Long.toString(value);
    }

    @Override
    protected void extractSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY) {
        int index = menu.slots.indexOf(slot);
        if (index < menu.kind.plain || index >= menu.kind.slots() || !slot.hasItem()) {
            super.extractSlot(graphics, slot, mouseX, mouseY);
            return;
        }
        // a chip shows its tier as a number instead of a stack count
        ItemStack stack = slot.getItem();
        graphics.item(stack, slot.x, slot.y, slot.x + slot.y * imageWidth);
        if (stack.getCount() > 1) {
            Canvas canvas = Canvas.of(graphics);
            canvas.text(Component.literal(Integer.toString(stack.getCount())), slot.x + 11, slot.y + 9, 0xFFFFFFFF);
        }
    }
}
