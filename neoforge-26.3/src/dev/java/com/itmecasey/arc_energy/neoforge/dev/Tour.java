package com.itmecasey.arc_energy.neoforge.dev;

import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Names;
import com.itmecasey.arc_energy.client.GuideScreen;
import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.machine.MachineBlockEntity;
import com.itmecasey.arc_energy.multiblock.BusBlockEntity;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.itmecasey.arcdriller.Augments;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;

/**
 * Development-only. {@code ARC_ENERGY_TOUR=shots} builds a scene, saves frames to the run folder and quits;
 * {@code play} builds the same scene with a stocked inventory and leaves the game to the player.
 */
public final class Tour {
    private static final boolean PLAY = "play".equals(System.getenv("ARC_ENERGY_TOUR"));
    private static final String WORLD = PLAY ? "arc_energy_play" : "arc_energy_shots";

    private record Step(int delay, Runnable action) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static boolean loading;
    private static boolean planned;
    private static boolean existing;
    private static int idle;
    private static int wait;
    private static int g;
    /** Where the showcase's ground is, kept in the world's own files so the scene keeps running after a reload. */
    private static int SCENE_GROUND = -61;

    private Tour() {
    }

    public static void install() {
        BarelyCoreClient.tick(minecraft -> tick());
        // keeps the scene running: the buses are emptied and the first pylon refilled, so power keeps moving for the pictures
        BarelyCoreEvents.serverTick(server -> {
            ServerLevel level = server.overworld();
            if (g == 0 || level.getGameTime() % 2 != 0) {
                return;
            }
            for (BlockPos pos : new BlockPos[] {new BlockPos(1, g + 1, 0), new BlockPos(9, g + 1, 0), new BlockPos(17, g + 1, 0), new BlockPos(23, g + 1, 0)}) {
                if (level.getBlockEntity(pos) instanceof BusBlockEntity bus && true) {
                    bus.battery().set(0);
                }
            }
            if (level.getBlockEntity(new BlockPos(0, g, 30)) instanceof PylonBlockEntity pylon) {
                pylon.battery().set((int) pylon.capacity());
            }
            if (level.getBlockEntity(new BlockPos(40, g, 30)) instanceof PylonBlockEntity last) {
                last.battery().set(0);
            }
        });
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (PLAY && planned && STEPS.isEmpty()) {
            return;
        }
        if (!PLAY && minecraft.mouseHandler.isMouseGrabbed()) {
            minecraft.mouseHandler.releaseMouse();
        }
        if (!loading) {
            createWorld(minecraft);
        } else if (!planned) {
            if (minecraft.level != null && minecraft.player != null && minecraft.gui.screen() == null && ++idle > 60) {
                planned = true;
                g = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
                if (existing) {
                    g = SCENE_GROUND;
                    return;
                }
                SCENE_GROUND = g;
                plan();
                wait = 5;
            }
        } else {
            if (wait > 0) {
                wait--;
                return;
            }
            Step step = STEPS.poll();
            if (step != null) {
                step.action().run();
                wait = STEPS.isEmpty() ? 0 : STEPS.peek().delay();
            }
        }
    }

    private static void createWorld(Minecraft minecraft) {
        if (minecraft.gui.overlay() != null || minecraft.level != null || minecraft.gui.screen() == null || ++idle < 20) {
            return;
        }
        if (!PLAY) {
            minecraft.options.pauseOnLostFocus = false;
            minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
        }
        LevelStorageSource source = minecraft.getLevelSource();
        if (PLAY && source.levelExists(WORLD)) {
            // the showcase world is kept: it opens as it was left, and nothing is rebuilt
            existing = true;
            loading = true;
            idle = 0;
            minecraft.createWorldOpenFlows().openWorld(WORLD, () -> {
            });
            return;
        }
        if (source.levelExists(WORLD)) {
            try (LevelStorageSource.LevelStorageAccess access = source.createAccess(WORLD)) {
                access.deleteLevel();
            } catch (IOException e) {
                System.out.println("ARC-ENERGY-TOUR could not delete the old world: " + e);
            }
        }
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
        loading = true;
        idle = 0;
        minecraft.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static void then(int delay, Runnable action) {
        STEPS.add(new Step(delay, action));
    }

    private static void shot(int delay, String name) {
        then(delay, () -> {
            Minecraft minecraft = Minecraft.getInstance();
            System.out.println("ARC-ENERGY-TOUR " + name + " screen=" + minecraft.gui.screen() + " menu=" + minecraft.player.containerMenu.getClass().getSimpleName());
            Screenshot.grab(minecraft.gameDirectory, "arc_energy_" + name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {
            });
        });
    }

    private static void onServer(Consumer<ServerPlayer> action) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }

    private static void command(String text) {
        onServer(player -> {
            MinecraftServer server = player.level().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withEntity(player), text);
        });
    }

    private static void set(ServerLevel level, int x, int y, int z, String block) {
        level.setBlock(new BlockPos(x, y, z), ModContent.blocks().get(block).defaultBlockState(), 3);
    }

    /** A box with windows on every face, a coil column and frames inside, a controller and two buses low on the front wall. */
    private static ControllerBlockEntity machine(ServerLevel level, int ox, int oz, int w, int h, int d, String controller) {
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                for (int z = 0; z < d; z++) {
                    boolean shell = x == 0 || y == 0 || z == 0 || x == w - 1 || y == h - 1 || z == d - 1;
                    level.setBlock(new BlockPos(ox + x, g + y, oz + z), Blocks.AIR.defaultBlockState(), 2);
                    if (shell) {
                        boolean wallX = x == 0 || x == w - 1;
                        boolean wallZ = z == 0 || z == d - 1;
                        boolean window = y >= 2 && y <= h - 3 && (wallZ && x >= 2 && x <= w - 3 || wallX && z >= 2 && z <= d - 3) && !(wallX && wallZ);
                        set(level, ox + x, g + y, oz + z, window ? "arc_glass" : "reactor_casing");
                    }
                }
            }
        }
        for (int x = w / 2 - 1; x <= w / 2 + 1; x++) {
            for (int z = d / 2 - 1; z <= d / 2 + 1; z++) {
                for (int y = 1; y < h - 1; y++) {
                    set(level, ox + x, g + y, oz + z, x == w / 2 && z == d / 2 ? "coil_core" : y % 2 == 0 ? "stabilizer_frame" : "coil_core");
                }
            }
        }
        set(level, ox + w / 2, g + 1, oz, controller);
        set(level, ox + 1, g + 1, oz, "matrix_bus");
        set(level, ox + w - 2, g + 1, oz, "matrix_bus");
        ControllerBlockEntity entity = (ControllerBlockEntity) level.getBlockEntity(new BlockPos(ox + w / 2, g + 1, oz));
        entity.scanNow();
        return entity;
    }

    private static void bare(ServerLevel level, int ox, int oz, int w, int h, int d) {
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                for (int z = 0; z < d; z++) {
                    boolean shell = x == 0 || y == 0 || z == 0 || x == w - 1 || y == h - 1 || z == d - 1;
                    level.setBlock(new BlockPos(ox + x, g + y, oz + z), Blocks.AIR.defaultBlockState(), 2);
                    if (shell) {
                        set(level, ox + x, g + y, oz + z, "reactor_casing");
                    }
                }
            }
        }
        set(level, ox + w / 2, g + 1, oz + d / 2, "coil_core");
        set(level, ox + w / 2, g + 1, oz, "reactor_controller");
        set(level, ox + 1, g + 1, oz, "matrix_bus");
        ((ControllerBlockEntity) level.getBlockEntity(new BlockPos(ox + w / 2, g + 1, oz))).scanNow();
    }

    private static void scene() {
        onServer(player -> {
            ServerLevel level = player.level();
            ControllerBlockEntity reactor = machine(level, 0, 0, 11, 9, 11, "reactor_controller");
            reactor.setItem(0, new ItemStack(ModContent.items().get("charged_arc_fuel_rod"), 64));
            reactor.setItem(1, new ItemStack(ModContent.items().get("voltite_crystal"), 8));
            machine(level, 16, 0, 9, 7, 9, "capacitor_controller");
            bare(level, 40, -30, 5, 5, 5);
            // pylons: 3, 8 and 16 tall, chained, with chips
            int[] masts = {1, 6, 14};
            int[] xs = {0, 18, 40};
            PylonBlockEntity[] towers = new PylonBlockEntity[3];
            for (int i = 0; i < 3; i++) {
                level.setBlock(new BlockPos(xs[i], g, 30), ModContent.blocks().get("pylon_base").defaultBlockState(), 3);
                for (int m = 1; m <= masts[i]; m++) {
                    set(level, xs[i], g + m, 30, "pylon_mast");
                }
                set(level, xs[i], g + masts[i] + 1, 30, "pylon_crown");
                towers[i] = (PylonBlockEntity) level.getBlockEntity(new BlockPos(xs[i], g, 30));
                towers[i].setItem(0, new ItemStack(Augments.chip("range"), 4));
                towers[i].setItem(1, new ItemStack(Augments.chip("speed"), 3));
                towers[i].check();
            }
            towers[0].toggle(towers[1].getBlockPos());
            towers[1].toggle(towers[2].getBlockPos());
            towers[2].setItem(4, new ItemStack(Augments.chip("parallel"), 2));
            level.setBlock(new BlockPos(52, g, 30), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            for (int x = 0; x < 3; x++) {
                set(level, 8 + x * 3, g, 12, x == 0 ? "arc_pulverizer" : x == 1 ? "resonance_refiner" : "astrite_ore");
            }
            ((MachineBlockEntity) level.getBlockEntity(new BlockPos(8, g, 12))).setItem(0, new ItemStack(ModContent.items().get("astrite_ore"), 16));
            ((MachineBlockEntity) level.getBlockEntity(new BlockPos(8, g, 12))).battery().insert(100000, false);
        });
    }

    private static void camera(String where) {
        command("tp @s " + where);
    }

    private static void plan() {
        then(1, () -> {
            command("time set noon");
            command("weather clear");
            camera("5.5 " + (g + 1) + " -12 0 8");
        });
        then(40, Tour::scene);
        if (PLAY) {
            then(20, () -> onServer(player -> {
                var inventory = player.getInventory();
                inventory.clearContent();
                int slot = 0;
                for (String name : Names.ITEMS) {
                    int count = name.startsWith("pylon_mast") || name.equals("reactor_casing") || name.equals("coil_core") || name.equals("arc_glass") ? 64 : 16;
                    if (name.equals("guide_book") || name.equals("pylon_linker") || name.endsWith("controller") || name.equals("pylon_base") || name.equals("pylon_crown")) {
                        count = 1;
                    }
                    inventory.setItem(slot++, new ItemStack(ModContent.items().get(name), count));
                }
                for (String chip : new String[] {"range", "speed", "capacity", "efficiency", "parallel"}) {
                    inventory.setItem(slot++, new ItemStack(Augments.chip(chip), 5));
                }
            }));
            return;
        }
        then(10, () -> {
            if (!Minecraft.getInstance().gui.hud.isHidden()) {
                Minecraft.getInstance().gui.hud.toggle();
            }
            onServer(player -> {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            camera("5.5 " + (g + 4) + " -16 0 12");
        });
        then(5, () -> camera("5.5 " + (g + 1) + " -3 0 8"));
        then(5, () -> onServer(player -> {
            if (player.level().getBlockEntity(new BlockPos(5, g + 1, 0)) instanceof ControllerBlockEntity c) {
                Menus.open(player, c);
                System.out.println("ARC-ENERGY-TOUR reactor menu open: " + player.containerMenu.getClass().getSimpleName());
            } else {
                System.out.println("ARC-ENERGY-TOUR no controller at the expected place");
            }
        }));
        shot(50, "13_gui_reactor");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(5, () -> camera("0.5 " + (g + 1) + " 27 0 8"));
        then(10, () -> onServer(player -> Menus.open(player, (ArcBlockEntity) player.level().getBlockEntity(new BlockPos(0, g, 30)))));
        shot(50, "14_gui_pylon");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(5, () -> camera("8.5 " + (g + 1) + " 9 0 8"));
        then(10, () -> onServer(player -> Menus.open(player, (ArcBlockEntity) player.level().getBlockEntity(new BlockPos(8, g, 12)))));
        shot(50, "15_gui_pulverizer");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        // the reference's angle: from a corner, above, looking down at the front and the left side
        then(5, () -> camera("34 " + (g + 9) + " -36 -45 28"));
        shot(150, "01_reference_angle");
        then(5, () -> camera("44 " + (g + 3.5) + " -35 -20 18"));
        shot(60, "04_bare_close");
        then(5, () -> camera("-3 " + (g + 4) + " -6 -30 12"));
        shot(60, "02_close_corner");
        then(5, () -> camera("5.5 " + (g + 6) + " -13 0 20"));
        shot(60, "03_front");
        then(5, () -> Minecraft.getInstance().stop());
    }

    private static void unusedTail() {
        then(10, () -> onServer(player -> {
            var inventory = player.getInventory();
            inventory.clearContent();
            for (int i = 0; i < Names.ITEMS.size(); i++) {
                inventory.setItem(9 + i, new ItemStack(ModContent.items().get(Names.ITEMS.get(i))));
            }
            player.setGameMode(GameType.SURVIVAL);
        }));
        then(30, () -> Minecraft.getInstance().gui.setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        shot(40, "16_icons");
        then(5, () -> {
            Minecraft.getInstance().player.closeContainer();
            onServer(player -> {
                player.getInventory().clearContent();
                player.getInventory().setSelectedSlot(0);
                player.getInventory().setItem(0, new ItemStack(ModContent.items().get("guide_book")));
            });
        });
        then(30, () -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
        });
        shot(50, "17_book");
        then(5, () -> guide(2, 1));
        shot(30, "18_book_reactor");
        then(5, () -> guide(5, 6));
        shot(30, "19_book_recipe");
        then(5, () -> {
            Minecraft.getInstance().player.closeContainer();
            Minecraft.getInstance().stop();
        });
    }

    private static void guide(int chapter, int pages) {
        if (Minecraft.getInstance().gui.screen() instanceof GuideScreen book) {
            book.open(chapter);
            for (int i = 0; i < pages; i++) {
                book.turn(1);
            }
        }
    }
}
