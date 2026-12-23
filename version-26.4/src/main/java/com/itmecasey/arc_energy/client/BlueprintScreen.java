package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.Blueprint;
import com.itmecasey.arc_energy.Config;
import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.arc_energy.multiblock.BlueprintPacket;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreScreen;
import com.itmecasey.barelycore.api.client.widget.Divider;
import com.itmecasey.barelycore.api.client.widget.NumberStepper;
import com.itmecasey.barelycore.api.client.widget.SectionHeader;
import com.itmecasey.barelycore.api.client.widget.SlideSwitch;
import com.itmecasey.barelycore.api.client.widget.TextButton;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Builder Helper panel opened by right-clicking an unformed Reactor, Capacitor, or Substation controller. */
public class BlueprintScreen extends CoreScreen {
    private static final int WIDTH = 292;
    private static final int HEIGHT = 236;
    private static final int ACCENT_CYAN = 0xFF35D6F0;
    private static final int ACCENT_AMBER = 0xFFE8A43C;
    private static final int OK_GREEN = 0xFF45D47A;
    private static final int ERR_RED = 0xFFE85A4A;

    private static final byte[] MATERIAL_KINDS = {
            Blueprint.CASING, Blueprint.GLASS, Blueprint.BUS, Blueprint.COIL, Blueprint.FRAME
    };
    private static final String[] MATERIAL_IDS = {
            "reactor_casing", "arc_glass", "matrix_bus", "coil_core", "stabilizer_frame"
    };
    private static final String[] MATERIAL_KEYS = {
            "casing", "glass", "bus", "coil", "frame"
    };

    private final ControllerBlockEntity controller;
    private boolean enabled;
    private boolean full;
    private int w;
    private int h;
    private int d;
    private boolean repair;

    public BlueprintScreen(ControllerBlockEntity controller) {
        super(Component.translatable("gui.arc_energy.blueprint.title"), WIDTH, HEIGHT);
        this.controller = controller;
        this.enabled = controller.guideEnabled();
        this.full = controller.guideFull();
        this.w = controller.guideW();
        this.h = controller.guideH();
        this.d = controller.guideD();
        this.repair = controller.hasRepairSnapshot();
    }

    private void sync(boolean clearRepair) {
        int[] clamped = Blueprint.clampSize(controller.kind, w, h, d,
                Config.minSize.get(), Config.maxWidthLimit(), Config.maxHeightLimit(), Config.maxDepthLimit());
        w = clamped[0];
        h = clamped[1];
        d = clamped[2];
        if (clearRepair) {
            repair = false;
        }
        controller.applyBlueprintClient(enabled, full, w, h, d, clearRepair);
        BarelyCorePayloads.sendToServer(new BlueprintPacket(controller.getBlockPos(), enabled, full, w, h, d, clearRepair));
    }

    private void stepOdd(int next, int current, int axis) {
        int target = next;
        if ((target & 1) == 0) {
            target = next > current ? next + 1 : next - 1;
        }
        if (axis == 0) {
            w = target;
        } else {
            d = target;
        }
        sync(false);
    }

    @Override
    protected void initWidgets() {
        int x = panelLeft() + 14;
        int y = panelTop();
        int leftW = 136;

        addRenderableWidget(new SlideSwitch(x, y + 40, () -> enabled, () -> {
            enabled = !enabled;
            sync(false);
        }, Component.translatable("gui.arc_energy.blueprint.show")));

        int rowY = y + 58;
        if (!repair) {
            addRenderableWidget(new SlideSwitch(x, rowY, () -> full, () -> {
                full = !full;
                sync(false);
            }, Component.translatable("gui.arc_energy.blueprint.all_layers")));
            rowY += 20;
        }

        addRenderableWidget(new Divider(x, rowY, leftW));
        rowY += 10;

        if (repair) {
            addRenderableWidget(new TextButton(x, rowY, leftW, Component.translatable("gui.arc_energy.blueprint.new"), () -> {
                sync(true);
                rebuildWidgets();
            }));
        } else {
            addRenderableWidget(new SectionHeader(x, rowY, leftW, Component.translatable("gui.arc_energy.blueprint.dimensions")));
            rowY += 16;
            boolean sub = controller.kind == Kind.SUBSTATION;
            int minH = sub ? Rules.SUBSTATION_MIN : Config.minSize.get();
            int minWD = sub ? Rules.SUBSTATION_MIN : ((Config.minSize.get() & 1) == 0 ? Config.minSize.get() + 1 : Config.minSize.get());
            int maxW = sub ? Rules.SUBSTATION_MAX : Config.maxWidthLimit();
            int maxH = sub ? Rules.SUBSTATION_MAX : Config.maxHeightLimit();
            int maxD = sub ? Rules.SUBSTATION_MAX : Config.maxDepthLimit();

            addRenderableWidget(new NumberStepper(x + 50, rowY, leftW - 50, minWD, maxW, () -> w,
                    next -> {
                        if (sub) {
                            w = next;
                            sync(false);
                        } else {
                            stepOdd(next, w, 0);
                        }
                    }, Component.translatable("gui.arc_energy.blueprint.width")));
            rowY += 18;

            addRenderableWidget(new NumberStepper(x + 50, rowY, leftW - 50, minH, maxH, () -> h,
                    next -> {
                        h = next;
                        sync(false);
                    }, Component.translatable("gui.arc_energy.blueprint.height")));
            rowY += 18;

            addRenderableWidget(new NumberStepper(x + 50, rowY, leftW - 50, minWD, maxD, () -> d,
                    next -> {
                        if (sub) {
                            d = next;
                            sync(false);
                        } else {
                            stepOdd(next, d, 2);
                        }
                    }, Component.translatable("gui.arc_energy.blueprint.depth")));
            rowY += 22;

            addRenderableWidget(new SectionHeader(x, rowY, leftW, Component.translatable("gui.arc_energy.blueprint.presets")));
            rowY += 14;

            if (sub) {
                int[][] presets = {{2, 2, 2}, {3, 3, 3}, {4, 4, 4}};
                int bw = 42;
                for (int i = 0; i < presets.length; i++) {
                    int[] p = presets[i];
                    addRenderableWidget(new TextButton(x + i * (bw + 5), rowY, bw,
                            Component.literal(p[0] + "×" + p[1] + "×" + p[2]), () -> {
                                w = p[0];
                                h = p[1];
                                d = p[2];
                                sync(false);
                            }));
                }
            } else {
                int[][] presets = {{5, 5, 5}, {7, 5, 7}, {9, 7, 9}, {11, 9, 11}};
                int bw = 66;
                for (int i = 0; i < presets.length; i++) {
                    int[] p = presets[i];
                    int col = i % 2;
                    int row = i / 2;
                    addRenderableWidget(new TextButton(x + col * (bw + 4), rowY + row * 15, bw,
                            Component.literal(p[0] + "×" + p[1] + "×" + p[2]), () -> {
                                w = p[0];
                                h = p[1];
                                d = p[2];
                                sync(false);
                            }));
                }
            }
        }

        // Right column header
        addRenderableWidget(new SectionHeader(panelLeft() + 170, y + 40, 108, Component.translatable("gui.arc_energy.blueprint.materials")));
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        int x = panelLeft();
        int y = panelTop();
        int text = canvas.color(Color.TEXT);
        int muted = canvas.color(Color.TEXT_MUTED);

        // Live mode/layer subtitle (CoreScreen already draws the panel title in the header bar)
        Blueprint.Plan plan = controller.activePlan();
        Blueprint.Evaluation eval = GhostRenderer.evaluateLive(controller);

        if (repair) {
            int missing = eval == null ? 0 : eval.totalMissing();
            int wrong = eval == null ? 0 : eval.totalWrong();
            Component sub = wrong > 0
                    ? Component.translatable("gui.arc_energy.blueprint.repair_wrong", missing, wrong)
                    : Component.translatable("gui.arc_energy.blueprint.repair_missing", missing);
            canvas.text(sub, x + 14, y + 22, wrong > 0 ? ERR_RED : ACCENT_AMBER);
        } else if (eval != null && !full && eval.activeLayer() >= 0) {
            canvas.text(Component.translatable("gui.arc_energy.blueprint.layer", eval.activeLayer() + 1, eval.totalLayers()),
                    x + 14, y + 22, ACCENT_CYAN);
        } else if (full) {
            canvas.text(Component.translatable("gui.arc_energy.blueprint.full_view", plan.w(), plan.h(), plan.d()),
                    x + 14, y + 22, ACCENT_CYAN);
        } else {
            canvas.text(Component.translatable("status.arc_energy." + controller.stat(2)), x + 14, y + 22, ACCENT_AMBER);
        }

        // Labels next to dimension steppers in Blueprint mode
        if (!repair) {
            canvas.text(Component.translatable("gui.arc_energy.blueprint.width"), x + 14, y + 106, muted);
            canvas.text(Component.translatable("gui.arc_energy.blueprint.height"), x + 14, y + 124, muted);
            canvas.text(Component.translatable("gui.arc_energy.blueprint.depth"), x + 14, y + 142, muted);
        }

        // Vertical separator between controls and materials
        canvas.fill(x + 160, y + 38, x + 161, y + HEIGHT - 34, 0x33FFFFFF);

        // Right column: live material counts
        int mx = x + 170;
        int my = y + 56;
        for (int i = 0; i < MATERIAL_KINDS.length; i++) {
            byte k = MATERIAL_KINDS[i];
            int need = plan.counts()[k];
            if (need <= 0) {
                continue;
            }
            int left = eval == null ? need : eval.remainingByKind()[k];
            ItemStack icon = new ItemStack(ModContent.items().get(MATERIAL_IDS[i]));
            canvas.item(icon, mx, my);
            canvas.text(Component.translatable("gui.arc_energy.blueprint.mat." + MATERIAL_KEYS[i]), mx + 20, my + 4, text);
            Component countText = Component.literal(left + "/" + need);
            int tw = canvas.textWidth(countText);
            canvas.text(countText, x + WIDTH - 14 - tw, my + 4, left == 0 ? OK_GREEN : ACCENT_AMBER);
            my += 24;
        }

        // Bottom status strip
        canvas.fill(x + 14, y + HEIGHT - 30, x + WIDTH - 14, y + HEIGHT - 29, 0x33FFFFFF);
        int status = controller.stat(2);
        canvas.text(Component.translatable("status.arc_energy." + status), x + 14, y + HEIGHT - 25, status == 0 ? OK_GREEN : ACCENT_AMBER);
        canvas.text(Component.translatable("gui.arc_energy.blueprint.hint"), x + 14, y + HEIGHT - 14, muted);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
