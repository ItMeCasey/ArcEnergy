package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.arc_energy.compat.ViewerLinks;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.client.widget.GlyphButton;
import com.itmecasey.barelycore.api.client.widget.TextButton;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The guide book: chapters down the left, pages with text and recipes on the right. */
public class GuideScreen extends CoreContainerScreen<GuideMenu> {
    private static final int WIDTH = 336;
    private static final int HEIGHT = 228;
    private static final int SIDE = 98;
    private static final int ACCENT = 0xFF2EC4D6;
    static final int RECIPE_Y = 54;
    static final int BODY_X = SIDE + 10;
    static final int BODY_WIDTH = WIDTH - BODY_X - 10;

    /** A page: its text is {@code book.arc_energy.<chapter>.<n>}, or a recipe. */
    record Page(String key, Recipe recipe) {
    }

    /** A crafting grid as it is shown: nine item ids, "" for an empty place. */
    record Recipe(String result, String[] cells) {
    }

    record Chapter(String key, ItemStack icon, List<Page> pages) {
    }

    private static final String[][] CHAPTERS = {
            {"start", "astrite_ore", "2"}, {"fuel", "charged_arc_fuel_rod", "4"}, {"reactor", "reactor_controller", "5"},
            {"capacitor", "capacitor_controller", "2"}, {"pylon", "pylon_crown", "4"}, {"recipes", "guide_book", "0"}};

    private List<Chapter> chapters;
    private int chapter;
    private int page;
    private GlyphButton previous;
    private GlyphButton next;

    public GuideScreen() {
        super(new GuideMenu(), Minecraft.getInstance().player.getInventory(), Component.translatable("gui.arc_energy.guide"), WIDTH, HEIGHT);
    }

    /** Nothing here moves: a click on an item opens its recipes (left) or what it is used in (right), in the installed viewer. */
    @Override
    protected void slotClicked(Slot slot, int slotId, int buttonNum, ContainerInput input) {
        if (slot != null && slot.hasItem() && input == ContainerInput.PICKUP) {
            ViewerLinks.show(slot.getItem().copy(), buttonNum == 1);
        }
    }

    @Override
    protected void drawLabels(Canvas canvas, int mouseX, int mouseY) {
        canvas.text(title, 8, 6, canvas.color(Color.TEXT));
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id.contains(":") ? id : ModInfo.ID + ":" + id)));
    }

    private static Page recipe(String result, String... cells) {
        return new Page("recipe", new Recipe(result, cells));
    }

    private static List<Chapter> book() {
        String i = "minecraft:iron_ingot", c = "minecraft:copper_ingot", r = "minecraft:redstone", g = "minecraft:gold_ingot";
        String d = "minecraft:diamond", gl = "minecraft:glass", rb = "minecraft:redstone_block", a = "minecraft:amethyst_shard";
        String ad = "astrite_dust", rd = "resonite_dust";
        List<Chapter> out = new ArrayList<>();
        for (String[] chapter : CHAPTERS) {
            List<Page> pages = new ArrayList<>();
            if (chapter[0].equals("recipes")) {
                pages.add(recipe("arc_pulverizer", i, "minecraft:piston", i, c, "minecraft:furnace", c, i, i, i));
                pages.add(recipe("resonance_refiner", i, gl, i, r, "minecraft:blast_furnace", ad, i, i, i));
                pages.add(recipe("reactor_casing", i, i, i, i, c, i, i, i, i));
                pages.add(recipe("arc_glass", i, gl, i, gl, gl, gl, i, gl, i));
                pages.add(recipe("coil_core", c, r, c, r, ad, r, c, r, c));
                pages.add(recipe("stabilizer_frame", i, rd, i, rd, gl, rd, i, rd, i));
                pages.add(recipe("matrix_bus", i, c, i, c, rb, c, i, c, i));
                pages.add(recipe("reactor_controller", "reactor_casing", d, "reactor_casing", d, "coil_core", d, "reactor_casing", "matrix_bus", "reactor_casing"));
                pages.add(recipe("capacitor_controller", "reactor_casing", g, "reactor_casing", g, "coil_core", g, "reactor_casing", "matrix_bus", "reactor_casing"));
                pages.add(recipe("pylon_base", i, c, i, c, "matrix_bus", c, i, i, i));
                pages.add(recipe("pylon_mast", i, c, i, i, c, i, i, c, i));
                pages.add(recipe("pylon_crown", i, a, i, d, "coil_core", d, i, i, i));
                pages.add(recipe("pylon_linker", "", "", rd, "", c, "", i, "", ""));
                pages.add(recipe("guide_book", "minecraft:book", ad, "", "", "", "", "", "", ""));
            } else {
                for (int n = 0; n < Integer.parseInt(chapter[2]); n++) {
                    pages.add(new Page(chapter[0] + "." + n, null));
                }
            }
            out.add(new Chapter(chapter[0], stack(chapter[1]), pages));
        }
        return out;
    }

    @Override
    protected void initWidgets() {
        if (chapters == null) {
            chapters = book();
        }
        int x = panelLeft();
        int y = panelTop();
        for (int n = 0; n < chapters.size(); n++) {
            int index = n;
            addRenderableWidget(new TextButton(x + 27, y + 30 + n * 22, SIDE - 32,
                    Component.translatable("book.arc_energy.chapter." + chapters.get(n).key()), () -> open(index)));
        }
        previous = addRenderableWidget(GlyphButton.plain(x + BODY_X, y + HEIGHT - 21, 16, Glyph.CHEVRON_LEFT, () -> false, () -> turn(-1),
                Component.translatable("gui.arc_energy.previous")));
        next = addRenderableWidget(GlyphButton.plain(x + WIDTH - 26, y + HEIGHT - 21, 16, Glyph.CHEVRON_RIGHT, () -> false, () -> turn(1),
                Component.translatable("gui.arc_energy.next")));
        updateWidgets();
    }

    /** Opens a chapter at its first page. */
    public void open(int index) {
        chapter = Math.floorMod(index, chapters.size());
        page = 0;
    }

    /** Forward or back a page, running on into the neighboring chapter. */
    public void turn(int by) {
        page += by;
        if (page < 0 && chapter > 0) {
            chapter--;
            page = chapters.get(chapter).pages().size() - 1;
        } else if (page >= chapters.get(chapter).pages().size() && chapter < chapters.size() - 1) {
            chapter++;
            page = 0;
        }
        page = Math.max(0, Math.min(page, chapters.get(chapter).pages().size() - 1));
    }

    @Override
    protected void updateWidgets() {
        if (chapters != null) {
            Recipe recipe = chapters.get(chapter).pages().get(page).recipe();
            for (int n = 0; n < 10; n++) {
                String id = recipe == null ? "" : n == 9 ? recipe.result() : recipe.cells()[n];
                menu.shown.setItem(n, id.isEmpty() ? ItemStack.EMPTY : stack(id));
            }
        }
        if (previous != null) {
            previous.active = chapter > 0 || page > 0;
            next.active = chapter < chapters.size() - 1 || page < chapters.get(chapter).pages().size() - 1;
        }
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        if (chapters == null) {
            return;
        }
        int x = panelLeft();
        int y = panelTop();
        int color = canvas.color(Color.TEXT);
        canvas.fill(x + SIDE, y + 8, x + SIDE + 1, y + HEIGHT - 8, 0x40808080);
        for (int n = 0; n < chapters.size(); n++) {
            canvas.fakeItem(chapters.get(n).icon(), x + 7, y + 28 + n * 22);
            if (n == chapter) {
                canvas.fill(x + 3, y + 28 + n * 22, x + 5, y + 44 + n * 22, ACCENT);
            }
        }
        Chapter current = chapters.get(chapter);
        Page shown = current.pages().get(page);
        int bx = x + BODY_X;
        int by = y + 30;
        Component heading = shown.recipe() == null ? Component.translatable("book.arc_energy." + shown.key() + ".title")
                : stack(shown.recipe().result()).getHoverName();
        canvas.text(heading, bx, y + 14, color);
        canvas.fill(bx, y + 25, x + WIDTH - 10, y + 26, ACCENT);
        if (shown.recipe() != null) {
            recipe(canvas, bx, y + RECIPE_Y);
        } else {
            for (FormattedCharSequence line : canvas.font().split(Component.translatable("book.arc_energy." + shown.key()), BODY_WIDTH)) {
                canvas.raw().text(canvas.font(), line, bx, by, color, false);
                by += 10;
            }
        }
        Component count = Component.literal((page + 1) + " / " + current.pages().size());
        canvas.text(count, bx + (BODY_WIDTH - canvas.textWidth(count)) / 2, y + HEIGHT - 17, color);
    }

    private void recipe(Canvas canvas, int left, int top) {
        int gx = left + (BODY_WIDTH - 120) / 2;
        for (int n = 0; n < 10; n++) {
            boolean result = n == 9;
            int sx = result ? gx + 100 : gx + n % 3 * 20;
            int sy = result ? top + 20 : top + n / 3 * 20;
            canvas.fill(sx, sy, sx + 18, sy + 18, 0x30604080);
            canvas.outline(sx, sy, 18, 18, result ? ACCENT : 0x60808080);
        }
        canvas.text(Component.literal("->"), gx + 71, top + 25, canvas.color(Color.TEXT));
    }
}
