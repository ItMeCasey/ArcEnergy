package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.menu.ArcMenu;
import com.itmecasey.arcdriller.Augments;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.client.widget.Gauge;
import com.itmecasey.barelycore.api.client.widget.ProgressArrow;
import com.itmecasey.barelycore.api.client.widget.ProgressBar;
import com.itmecasey.barelycore.api.client.widget.TextButton;
import com.itmecasey.barelycore.api.client.widget.UpgradeStrip;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Spacious, card-grouped screen shared by every Arc Energy machine, pylon, and formed multiblock controller. */
public class ArcScreen extends CoreContainerScreen<ArcMenu> {
    private static final int FE_COLOR = 0xFF35D6F0;
    private static final int HEAT_COLOR = 0xFFE8742C;
    private static final int OK_GREEN = 0xFF45D47A;
    private static final int CARD_FILL = 0x26000000;

    private Gauge gauge;
    private Gauge infuseGauge;
    private ProgressArrow progress;
    private ProgressBar heat;
    private ProgressBar fuel;

    public ArcScreen(ArcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ArcMenu.WIDTH, ArcMenu.height(menu.kind));
    }

    @Override
    protected void initWidgets() {
        int x = panelLeft();
        int y = panelTop();
        Kind kind = menu.kind;
        int gaugeH = switch (kind) {
            case REACTOR -> 92;
            case INFUSER -> 74;
            case PULVERIZER, REFINER -> 68;
            default -> 62;
        };
        gauge = addRenderableWidget(new Gauge(x + 12, y + 24, 16, gaugeH, Component.translatable("gui.arc_energy.energy"), "FE"));
        if (kind.chips.length > 0) {
            List<ItemStack> icons = new ArrayList<>();
            for (String chip : kind.chips) {
                icons.add(new ItemStack(Augments.chip(chip)));
            }
            UpgradeStrip strip = new UpgradeStrip(x, y - ArcMenu.LIFT, ArcMenu.strip(kind),
                    i -> menu.slots.get(kind.plain + i).hasItem(), icons);
            addRenderableOnly(strip);
            addExtraArea(strip::area);
        }
        if (kind == Kind.PULVERIZER) {
            progress = addRenderableWidget(new ProgressArrow(x + 94, y + 65, 32, 14, FE_COLOR));
        } else if (kind == Kind.REFINER) {
            progress = addRenderableWidget(new ProgressArrow(x + 100, y + 65, 32, 14, FE_COLOR));
        } else if (kind == Kind.INFUSER) {
            infuseGauge = addRenderableWidget(new Gauge(x + 68, y + 50, 14, 48,
                    Component.translatable("gui.arc_energy.infuse"), "mB"));
            progress = addRenderableWidget(new ProgressArrow(x + 118, y + 63, 32, 14, FE_COLOR));
            addRenderableWidget(new TextButton(x + 36, y + 84, 28, Component.translatable("gui.arc_energy.dump"),
                    () -> sendButton(0)));
        }
        if (kind == Kind.REACTOR) {
            heat = addRenderableWidget(new ProgressBar(x + 70, y + 56, 92, 6, Component.translatable("gui.arc_energy.heat")));
            fuel = addRenderableWidget(new ProgressBar(x + 40, y + 109, 76, 5, Component.translatable("gui.arc_energy.fuel")));
        }
    }

    @Override
    protected void updateWidgets() {
        long capacity = menu.capacity();
        gauge.update(capacity == 0 ? 0 : (int) (menu.energy() * 1000 / capacity), 1000, FE_COLOR);
        if (infuseGauge != null) {
            Infusion active = Infusion.byOrdinal(menu.stat(2));
            infuseGauge.update(menu.stat(3), Infusion.CAPACITY, active.color);
        }
        if (progress != null) {
            progress.update(menu.stat(1), 1000);
        }
        if (heat != null) {
            heat.update(menu.stat(0), 100);
            fuel.update(menu.stat(1), 1000);
        }
    }

    private void drawCard(Canvas canvas, int x, int y, int w, int h) {
        canvas.fill(x, y, x + w, y + h, CARD_FILL);
        canvas.outline(x, y, w, h, canvas.color(Color.BORDER));
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        int x = panelLeft();
        int y = panelTop();
        int text = canvas.color(Color.TEXT);
        int muted = canvas.color(Color.TEXT_MUTED);
        Kind kind = menu.kind;

        // Horizontal divider separating the machine workspace from player inventory
        int invDivY = y + ArcMenu.invY(kind) - 8;
        canvas.fill(x + 12, invDivY, x + ArcMenu.WIDTH - 12, invDivY + 1, 0x33FFFFFF);

        Component energyLine = Component.literal(format(menu.energy()) + " / " + format(menu.capacity()) + " FE");
        Component rateLine = Component.translatable("gui.arc_energy.rate", format(menu.rate()));

        if (kind == Kind.REACTOR) {
            drawCard(canvas, x + 36, y + 24, 164, 44);
            int status = menu.stat(2);
            Component statusText = Component.translatable("status.arc_energy." + status);
            canvas.text(energyLine, x + 42, y + 29, text);
            canvas.text(statusText, x + 194 - canvas.textWidth(statusText), y + 29, status == 0 ? OK_GREEN : HEAT_COLOR);
            canvas.text(rateLine, x + 42, y + 41, FE_COLOR);
            if (menu.stat(3) > 0) {
                Component sizeText = Component.translatable("gui.arc_energy.size", menu.stat(3), menu.stat(4), menu.stat(5));
                canvas.text(sizeText, x + 194 - canvas.textWidth(sizeText), y + 41, muted);
            }
            int heatPct = menu.stat(0);
            canvas.text(Component.translatable("gui.arc_energy.heat"), x + 42, y + 55, muted);
            Component heatText = Component.literal(heatPct + "%");
            canvas.text(heatText, x + 194 - canvas.textWidth(heatText), y + 55, heatPct >= 50 ? HEAT_COLOR : muted);

            // Slot labels and output highlight
            canvas.text(Component.translatable("gui.arc_energy.fuel"), x + 40, y + 75, muted);
            canvas.text(Component.translatable("gui.arc_energy.catalyst"), x + 76, y + 75, muted);
            Component outLabel = Component.translatable("gui.arc_energy.output");
            canvas.text(outLabel, x + 176 - canvas.textWidth(outLabel) / 2, y + 75, muted);
            canvas.text(Component.literal("->"), x + 136, y + 90, muted);
            canvas.outline(x + 167, y + 85, 18, 18, 0x66E8A43C);
            return;
        }

        if (kind == Kind.INFUSER) {
            drawCard(canvas, x + 36, y + 24, 164, 20);
            canvas.text(energyLine, x + 42, y + 30, text);
            canvas.text(rateLine, x + 194 - canvas.textWidth(rateLine), y + 30, FE_COLOR);
            canvas.text(Component.translatable("gui.arc_energy.infuse"), x + 35, y + 50, muted);
            canvas.text(Component.translatable("gui.arc_energy.input"), x + 88, y + 50, muted);
            canvas.text(Component.translatable("gui.arc_energy.output"), x + 152, y + 50, muted);
            canvas.outline(x + 159, y + 61, 18, 18, 0x6635D6F0);
            Infusion active = Infusion.byOrdinal(menu.stat(2));
            if (active != Infusion.NONE && menu.stat(3) > 0) {
                Component label = Component.translatable("gui.arc_energy.infusion." + active.id);
                canvas.text(label, x + 88, y + 88, active.color);
            }
            return;
        }

        if (kind == Kind.PULVERIZER || kind == Kind.REFINER) {
            drawCard(canvas, x + 36, y + 24, 164, 20);
            canvas.text(energyLine, x + 42, y + 30, text);
            canvas.text(rateLine, x + 194 - canvas.textWidth(rateLine), y + 30, FE_COLOR);
            if (kind == Kind.PULVERIZER) {
                canvas.text(Component.translatable("gui.arc_energy.input"), x + 56, y + 52, muted);
                canvas.text(Component.translatable("gui.arc_energy.output"), x + 132, y + 52, muted);
                canvas.outline(x + 139, y + 63, 18, 18, 0x6635D6F0);
            } else {
                canvas.text(Component.translatable("gui.arc_energy.inputs"), x + 52, y + 52, muted);
                canvas.text(Component.translatable("gui.arc_energy.output"), x + 138, y + 52, muted);
                canvas.outline(x + 145, y + 63, 18, 18, 0x6635D6F0);
            }
            return;
        }

        // Pylon, Capacitor, Substation telemetry card
        drawCard(canvas, x + 36, y + 24, 164, 62);
        int status = menu.stat(2);
        Component statusText = Component.translatable("status.arc_energy." + status);
        canvas.text(energyLine, x + 42, y + 29, text);
        canvas.text(statusText, x + 194 - canvas.textWidth(statusText), y + 29, status == 0 ? OK_GREEN : HEAT_COLOR);
        canvas.text(Component.translatable("gui.arc_energy.rate_label"), x + 42, y + 41, muted);
        canvas.text(rateLine, x + 194 - canvas.textWidth(rateLine), y + 41, FE_COLOR);
        canvas.fill(x + 42, y + 53, x + 194, y + 54, 0x28FFFFFF);

        if (kind == Kind.PYLON) {
            canvas.text(Component.translatable("gui.arc_energy.range_label"), x + 42, y + 58, muted);
            Component rangeVal = Component.translatable("gui.arc_energy.blocks", menu.stat(1));
            canvas.text(rangeVal, x + 194 - canvas.textWidth(rangeVal), y + 58, text);
            canvas.text(Component.translatable("gui.arc_energy.links_label"), x + 42, y + 71, muted);
            Component linksVal = Component.translatable("gui.arc_energy.links_value", menu.stat(6), menu.stat(3));
            canvas.text(linksVal, x + 194 - canvas.textWidth(linksVal), y + 71, text);
        } else {
            canvas.text(Component.translatable("gui.arc_energy.size_label"), x + 42, y + 58, muted);
            Component sizeVal = menu.stat(3) > 0
                    ? Component.translatable("gui.arc_energy.size", menu.stat(3), menu.stat(4), menu.stat(5))
                    : Component.literal("-");
            canvas.text(sizeVal, x + 194 - canvas.textWidth(sizeVal), y + 58, text);
            String labelKey = kind == Kind.SUBSTATION ? "gui.arc_energy.buffer_label" : "gui.arc_energy.charge_label";
            canvas.text(Component.translatable(labelKey), x + 42, y + 71, muted);
            long cap = menu.capacity();
            Component pct = Component.literal((cap > 0 ? menu.energy() * 100 / cap : 0) + "%");
            canvas.text(pct, x + 194 - canvas.textWidth(pct), y + 71, FE_COLOR);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (hoveredSlot != null && !hoveredSlot.hasItem()) {
            List<Component> lines = emptySlotTooltip(menu.slots.indexOf(hoveredSlot));
            if (!lines.isEmpty()) {
                Canvas.of(graphics).tooltip(lines, mouseX, mouseY);
            }
        }
    }

    private List<Component> emptySlotTooltip(int index) {
        Kind kind = menu.kind;
        if (index >= kind.plain && index < kind.slots()) {
            String chip = kind.chips[index - kind.plain];
            return List.of(
                    new ItemStack(Augments.chip(chip)).getHoverName().copy().withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.arc_energy.chip." + chip).withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.arc_energy.chip.max").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (index < 0 || index >= kind.plain) {
            return List.of();
        }
        return switch (kind) {
            case REACTOR -> switch (index) {
                case 0 -> List.of(Component.translatable("gui.arc_energy.slot.fuel"));
                case 1 -> List.of(Component.translatable("gui.arc_energy.slot.voltite"));
                case 2 -> List.of(Component.translatable("gui.arc_energy.slot.heliox"));
                default -> List.of(Component.translatable("gui.arc_energy.slot.slag"));
            };
            case INFUSER -> switch (index) {
                case 0 -> List.of(
                        Component.translatable("gui.arc_energy.slot.infuse").withStyle(ChatFormatting.AQUA),
                        Component.translatable("gui.arc_energy.slot.infuse_items").withStyle(ChatFormatting.GRAY));
                case 1 -> List.of(Component.translatable("gui.arc_energy.slot.infuse_base"));
                default -> List.of(Component.translatable("gui.arc_energy.slot.output"));
            };
            case PULVERIZER -> index == 0
                    ? List.of(Component.translatable("gui.arc_energy.slot.pulverize_in"))
                    : List.of(Component.translatable("gui.arc_energy.slot.output"));
            case REFINER -> index < 2
                    ? List.of(Component.translatable("gui.arc_energy.slot.refine_in"))
                    : List.of(Component.translatable("gui.arc_energy.slot.output"));
            default -> List.of();
        };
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
        // a chip shows its tier as a right-aligned shadowed number instead of a stack count
        ItemStack stack = slot.getItem();
        graphics.item(stack, slot.x, slot.y, slot.x + slot.y * imageWidth);
        if (stack.getCount() > 1) {
            Canvas canvas = Canvas.of(graphics);
            Component tierText = Component.literal(Integer.toString(stack.getCount()));
            canvas.shadowText(tierText, slot.x + 16 - canvas.textWidth(tierText), slot.y + 9, 0xFFFFFFFF);
        }
    }
}
