package com.itmecasey.arc_energy.neoforge.dev;

import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Names;
import com.itmecasey.arc_energy.client.BlueprintScreen;
import com.itmecasey.arc_energy.client.GuideScreen;
import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.machine.InfuserBlockEntity;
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
    private static final boolean BENCH = "bench".equals(System.getenv("ARC_ENERGY_TOUR"));
    private static final String WORLD = PLAY ? "arc_energy_play" : BENCH ? "arc_energy_bench" : "arc_energy_shots";

    private record Step(int delay, Runnable action) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static boolean loading;
    private static boolean planned;
    private static boolean existing;
    private static boolean capDraining;
    private static int idle;
    private static int wait;
    private static int g;
    /** Where the showcase's ground is; detected from the saved controller when reloading. */
    private static int SCENE_GROUND = -60;

    private Tour() {
    }

    public static void install() {
        BarelyCoreClient.tick(minecraft -> tick());
        // keeps the scene running: the buses are emptied and the first pylon refilled, so power keeps moving for the pictures
        BarelyCoreEvents.serverTick(server -> {
            ServerLevel level = server.overworld();
            if (g == 0) {
                return;
            }
            for (BlockPos pos : new BlockPos[] {new BlockPos(1, g + 1, 0), new BlockPos(9, g + 1, 0)}) {
                if (level.getBlockEntity(pos) instanceof BusBlockEntity bus) {
                    bus.battery().set(0);
                }
            }
            if (level.getBlockEntity(new BlockPos(5, g + 1, 0)) instanceof ControllerBlockEntity reactor && reactor.formed()) {
                if (reactor.getItem(0).isEmpty()) {
                    reactor.setItem(0, new ItemStack(ModContent.items().get("charged_arc_fuel_rod"), 64));
                }
                if (reactor.getItem(3).getCount() >= reactor.getItem(3).getMaxStackSize()) {
                    reactor.setItem(3, ItemStack.EMPTY);
                }
            }
            if (level.getBlockEntity(new BlockPos(20, g + 1, 0)) instanceof ControllerBlockEntity cap && cap.formed()) {
                if (cap.energy() >= cap.capacity() * 0.90) {
                    capDraining = true;
                } else if (cap.energy() <= cap.capacity() * 0.35) {
                    capDraining = false;
                }
                var capInBe = level.getBlockEntity(new BlockPos(17, g + 1, 0));
                var capOutBe = level.getBlockEntity(new BlockPos(23, g + 1, 0));
                if (!capDraining) {
                    if (capInBe instanceof BusBlockEntity capIn) {
                        capIn.setOutput(false);
                        capIn.battery().set(capIn.battery().capacity());
                    }
                    if (capOutBe instanceof BusBlockEntity capOut) {
                        capOut.setOutput(false);
                        capOut.battery().set(0);
                    }
                } else {
                    if (capInBe instanceof BusBlockEntity capIn) {
                        capIn.setOutput(false);
                        capIn.battery().set(0);
                    }
                    if (capOutBe instanceof BusBlockEntity capOut) {
                        capOut.setOutput(true);
                        capOut.battery().set(0);
                    }
                }
            }
            if (level.getBlockEntity(new BlockPos(0, g, 30)) instanceof PylonBlockEntity pylon) {
                pylon.battery().set((int) pylon.capacity());
            }
            for (BlockPos pos : new BlockPos[] {new BlockPos(48, g, 28), new BlockPos(50, g, 28)}) {
                if (level.getBlockEntity(pos) instanceof BusBlockEntity subBus) {
                    subBus.battery().set(0);
                }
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
                    int detected = SCENE_GROUND;
                    for (int y = -63; y <= -57; y++) {
                        if (minecraft.level.getBlockEntity(new BlockPos(20, y, 0)) instanceof ControllerBlockEntity
                                || minecraft.level.getBlockEntity(new BlockPos(5, y, 0)) instanceof ControllerBlockEntity) {
                            detected = y - 1;
                            break;
                        }
                    }
                    g = detected;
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
        // Verify matrix_bus texturing on plinth, corner column, upper truss, and roof
        set(level, ox + 1, g, oz, "matrix_bus");
        set(level, ox, g + 2, oz, "matrix_bus");
        set(level, ox + w - 2, g + h - 1, oz, "matrix_bus");
        set(level, ox + 1, g + h - 1, oz, "matrix_bus");
        ((ControllerBlockEntity) level.getBlockEntity(new BlockPos(ox + w / 2, g + 1, oz))).scanNow();
    }

    private static void scene() {
        onServer(player -> {
            ServerLevel level = player.level();
            ControllerBlockEntity reactor = machine(level, 0, 0, 11, 9, 11, "reactor_controller");
            reactor.setItem(0, new ItemStack(ModContent.items().get("charged_arc_fuel_rod"), 64));
            reactor.setItem(1, new ItemStack(ModContent.items().get("voltite_crystal"), 8));
            ControllerBlockEntity cap = machine(level, 16, 0, 9, 7, 9, "capacitor_controller");
            BusBlockEntity capBus = (BusBlockEntity) level.getBlockEntity(cap.buses().get(0));
            capBus.setOutput(false);
            capBus.battery().set(capBus.battery().capacity());
            cap.serverTick();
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
            // 3x3x3 Substation linked from towers[2] + compact 2x2x2 Substation beside it
            for (int x = 0; x < 3; x++) {
                for (int y = 0; y < 3; y++) {
                    for (int z = 0; z < 3; z++) {
                        boolean shell = x == 0 || y == 0 || z == 0 || x == 2 || y == 2 || z == 2;
                        boolean win = y == 1 && ((z == 0 && x == 1) || (z == 2 && x == 1) || (x == 0 && z == 1) || (x == 2 && z == 1));
                        set(level, 48 + x, g + y, 28 + z, !shell ? "coil_core" : win ? "arc_glass" : "reactor_casing");
                    }
                }
            }
            set(level, 49, g, 28, "substation_controller");
            set(level, 48, g, 28, "matrix_bus");
            set(level, 50, g, 28, "matrix_bus");
            ControllerBlockEntity sub3 = (ControllerBlockEntity) level.getBlockEntity(new BlockPos(49, g, 28));
            sub3.scanNow();
            sub3.serverTick();
            towers[2].toggle(sub3.getBlockPos());
            for (int x = 0; x < 2; x++) {
                for (int y = 0; y < 2; y++) {
                    for (int z = 0; z < 2; z++) {
                        set(level, 54 + x, g + y, 29 + z, "reactor_casing");
                    }
                }
            }
            set(level, 54, g, 29, "substation_controller");
            set(level, 55, g, 29, "matrix_bus");
            set(level, 55, g + 1, 29, "matrix_bus");
            ((ControllerBlockEntity) level.getBlockEntity(new BlockPos(54, g, 29))).scanNow();
            for (int x = 0; x <= 28; x += 2) {
                String block = switch (x) {
                    case 0, 2 -> "arc_pulverizer";
                    case 4, 6 -> "resonance_refiner";
                    case 8 -> "pylon_base";
                    case 10 -> "pylon_mast";
                    case 12 -> "pylon_crown";
                    case 14 -> "reactor_casing";
                    case 16 -> "arc_glass";
                    case 18 -> "coil_core";
                    case 20 -> "stabilizer_frame";
                    case 22 -> "matrix_bus";
                    case 24 -> "reactor_controller";
                    case 26 -> "capacitor_controller";
                    default -> "substation_controller";
                };
                set(level, x, g, 18, block);
            }
            String[] ores = {"astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore"};
            String[] deepOres = {"deepslate_astrite_ore", "deepslate_resonite_ore", "deepslate_voltite_ore", "deepslate_heliox_ore"};
            for (int i = 0; i < ores.length; i++) {
                set(level, 8 + i * 2, g, 21, ores[i]);
                set(level, 8 + i * 2, g, 23, deepOres[i]);
            }
            // Idle & lit Arc Infusers beside the pulverizers
            set(level, -4, g, 18, "arc_infuser");
            set(level, -2, g, 18, "arc_infuser");
            InfuserBlockEntity litInf = (InfuserBlockEntity) level.getBlockEntity(new BlockPos(-2, g, 18));
            litInf.setItem(0, new ItemStack(ModContent.items().get("astrite_dust"), 16));
            litInf.setItem(1, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 64));
            litInf.battery().set(1_000_000);
            // Lit pulverizer at x=2, lit refiner at x=6
            MachineBlockEntity litPulv = (MachineBlockEntity) level.getBlockEntity(new BlockPos(2, g, 18));
            litPulv.setItem(0, new ItemStack(ModContent.items().get("astrite_ore"), 16));
            litPulv.battery().set(1_000_000);
            MachineBlockEntity litRef = (MachineBlockEntity) level.getBlockEntity(new BlockPos(6, g, 18));
            litRef.setItem(0, new ItemStack(ModContent.items().get("empty_arc_fuel_rod"), 16));
            litRef.setItem(1, new ItemStack(ModContent.items().get("resonite_dust"), 16));
            litRef.battery().set(1_000_000);
        });
    }

    private static void camera(String where) {
        command("tp @s " + where);
    }

    private static void logFps(String label) {
        Minecraft mc = Minecraft.getInstance();
        long us = com.itmecasey.arc_energy.client.StructureRenderer.lastSubmitNanos / 1000L;
        System.out.println("ARC-ENERGY-FPS " + label
                + " fps=" + mc.getFps()
                + " submitUs=" + us
                + " vsync=" + mc.options.enableVsync().get()
                + " maxFps=" + mc.options.framerateLimit().get());
    }

    private static void plan() {
        then(1, () -> {
            command("time set noon");
            command("weather clear");
            camera("5.5 " + (g + 1) + " -12 0 8");
        });
        then(40, Tour::scene);
        if (BENCH) {
            Bench.append(g, Tour::then, Tour::camera);
            return;
        }
        if (PLAY) {
            then(20, () -> onServer(player -> {
                var inventory = player.getInventory();
                inventory.clearContent();
                int slot = 0;
                for (String name : Names.ITEMS) {
                    if (name.startsWith("deepslate_") || name.equals("guide_book")) {
                        continue;
                    }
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
        then(5, () -> camera("20.5 " + (g + 1) + " -3 0 8"));
        then(10, () -> onServer(player -> Menus.open(player, (ArcBlockEntity) player.level().getBlockEntity(new BlockPos(20, g + 1, 0)))));
        shot(50, "13b_gui_capacitor");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(5, () -> camera("49.5 " + (g + 1) + " 25 0 8"));
        then(10, () -> onServer(player -> Menus.open(player, (ArcBlockEntity) player.level().getBlockEntity(new BlockPos(49, g, 28)))));
        shot(50, "13c_gui_substation");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(5, () -> camera("0.5 " + (g + 1) + " 27 0 8"));
        then(10, () -> onServer(player -> Menus.open(player, (ArcBlockEntity) player.level().getBlockEntity(new BlockPos(0, g, 30)))));
        shot(50, "14_gui_pylon");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(5, () -> camera("2.5 " + (g + 1) + " 15 0 8"));
        then(10, () -> onServer(player -> Menus.open(player, (ArcBlockEntity) player.level().getBlockEntity(new BlockPos(2, g, 18)))));
        shot(50, "15_gui_pulverizer");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(5, () -> camera("6.5 " + (g + 1) + " 15 0 8"));
        then(10, () -> onServer(player -> Menus.open(player, (ArcBlockEntity) player.level().getBlockEntity(new BlockPos(6, g, 18)))));
        shot(50, "15b_gui_refiner");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(5, () -> camera("-1.5 " + (g + 1) + " 15 0 8"));
        then(10, () -> onServer(player -> Menus.open(player, (ArcBlockEntity) player.level().getBlockEntity(new BlockPos(-2, g, 18)))));
        shot(50, "15c_gui_infuser");
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        then(10, () -> {
            GuideScreen screen = new GuideScreen();
            Minecraft.getInstance().gui.setScreen(screen);
            screen.open(2);
        });
        shot(40, "16_gui_guide");
        if (com.itmecasey.barelycore.api.compat.BarelyCoreMods.isLoaded("bei")) {
            then(10, () -> {
                try {
                    var ofType = Class.forName("com.itmecasey.bei.index.RecipeIndex").getMethod("ofType", String.class);
                    int pulv = ((java.util.List<?>) ofType.invoke(null, "arc_energy:pulverizing")).size();
                    int ref = ((java.util.List<?>) ofType.invoke(null, "arc_energy:refining")).size();
                    int inf = ((java.util.List<?>) ofType.invoke(null, "arc_energy:infusing")).size();
                    int react = ((java.util.List<?>) ofType.invoke(null, "arc_energy:reactor_fuel")).size();
                    System.out.println("ARC-ENERGY-VIEWER pulverizing=" + pulv + " refining=" + ref + " infusing=" + inf + " reactor_fuel=" + react);
                } catch (ReflectiveOperationException | LinkageError e) {
                    System.out.println("ARC-ENERGY-VIEWER error=" + e);
                }
                com.itmecasey.arc_energy.compat.ViewerLinks.show(new ItemStack(ModContent.items().get("arcsteel_ingot")), false);
            });
            shot(40, "16b_bei_infusing");
            then(5, () -> com.itmecasey.arc_energy.compat.ViewerLinks.show(new ItemStack(ModContent.items().get("depleted_resonance_slag")), false));
            shot(40, "16c_bei_reactor");
        }
        then(5, () -> Minecraft.getInstance().player.closeContainer());
        // Comprehensive visual tour shots
        then(5, () -> camera("-6 " + (g + 14) + " -8 -40 28"));
        shot(120, "01_reactor_iso");
        then(5, () -> camera("5.5 " + (g + 4.5) + " -10 0 8"));
        shot(60, "02_reactor_front");
        then(5, () -> camera("5.5 " + (g + 2.2) + " -4.5 0 4"));
        shot(60, "02b_reactor_front_closeup");
        then(5, () -> camera("-2.2 " + (g + 3.0) + " -3.8 -32 8"));
        shot(60, "02c_reactor_corner_closeup");
        then(5, () -> camera("12 " + (g + 11) + " -7 -36 27"));
        shot(60, "03_capacitor_iso");
        then(5, () -> camera("20.5 " + (g + 3.0) + " -6.5 0 4"));
        shot(60, "03b_capacitor_front_closeup");
        // Quick 3-angle FPS check (away vs running reactor w/ StructureArcs vs capacitor)
        then(5, () -> camera("5.5 " + (g + 4) + " -8 180 0"));
        then(30, () -> logFps("away"));
        then(5, () -> camera("5.5 " + (g + 4.5) + " -10.5 0 4"));
        then(30, () -> logFps("reactor"));
        then(5, () -> camera("20.5 " + (g + 4.0) + " -9.5 0 4"));
        then(30, () -> logFps("capacitor"));
        then(5, () -> camera("35 " + (g + 8) + " -35 -45 27"));
        shot(60, "04_min_reactor");
        then(5, () -> camera("-8 " + (g + 8) + " 12 -50 5"));
        shot(60, "05_pylons");
        then(5, () -> camera("44 " + (g + 7.5) + " 20.5 -35 22"));
        shot(60, "05b_substation_iso");
        then(5, () -> camera("51.5 " + (g + 2.5) + " 22.0 0 8"));
        shot(60, "05c_substation_front");
        then(5, () -> camera("49.5 " + (g + 4.2) + " 26.2 0 38"));
        shot(60, "05d_substation_corner_closeup");
        // Builder Helper test pad at (-18, g, 14) facing NORTH (projects backward to z = 14..18)
        then(5, () -> onServer(player -> {
            ServerLevel level = player.level();
            BlockPos ctrlPos = new BlockPos(-18, g, 14);
            level.setBlock(ctrlPos, ModContent.blocks().get("reactor_controller").defaultBlockState(), 3);
            if (level.getBlockEntity(ctrlPos) instanceof ControllerBlockEntity c) {
                c.onPlaced(level, ctrlPos);
            }
            set(level, -20, g, 14, "reactor_casing");
            set(level, -16, g, 14, "reactor_casing");
            level.setBlock(new BlockPos(-18, g, 15), Blocks.DIRT.defaultBlockState(), 3);
        }));
        then(5, () -> camera("-14.5 " + (g + 4.8) + " 8.5 34 32"));
        shot(40, "08_blueprint_layer0");
        then(5, () -> onServer(player -> {
            ServerLevel level = player.level();
            for (int x = -20; x <= -16; x++) {
                for (int z = 14; z <= 18; z++) {
                    if (x == -18 && z == 14) {
                        continue;
                    }
                    set(level, x, g, z, "reactor_casing");
                }
            }
        }));
        then(5, () -> camera("-14.5 " + (g + 5.2) + " 8.5 34 32"));
        shot(40, "08b_blueprint_layer1");
        then(10, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.getBlockEntity(new BlockPos(-18, g, 14)) instanceof ControllerBlockEntity c) {
                mc.gui.setScreen(new BlueprintScreen(c));
            }
        });
        shot(30, "08c_blueprint_gui");
        then(5, () -> {
            Minecraft.getInstance().gui.setScreen(null);
            onServer(player -> {
                ServerLevel level = player.level();
                level.setBlock(new BlockPos(48, g + 2, 28), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(new BlockPos(49, g + 1, 28), Blocks.AIR.defaultBlockState(), 3);
            });
        });
        then(5, () -> camera("45.5 " + (g + 4.2) + " 23.0 -36 22"));
        shot(50, "08d_repair_ghost");
        then(5, () -> onServer(player -> {
            if (player.level().getBlockEntity(new BlockPos(-2, g, 18)) instanceof InfuserBlockEntity litInf) {
                litInf.battery().set(1_000_000);
            }
        }));
        then(5, () -> camera("6.0 " + (g + 4.4) + " 11.5 0 24"));
        shot(60, "06_machines_and_blocks");
        then(5, () -> camera("4.5 " + (g + 2.2) + " 13.5 -5 22"));
        shot(60, "06b_machines_close");
        then(5, () -> camera("-1.6 " + (g + 1.8) + " 14.8 18 22"));
        shot(60, "06c_infuser_closeup");
        then(10, () -> onServer(player -> {
            var inventory = player.getInventory();
            inventory.clearContent();
            for (int i = 0; i < Names.ITEMS.size(); i++) {
                inventory.setItem(i, new ItemStack(ModContent.items().get(Names.ITEMS.get(i))));
            }
            player.setGameMode(GameType.SURVIVAL);
        }));
        then(30, () -> Minecraft.getInstance().gui.setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        shot(40, "07_inventory_icons");
        then(5, () -> {
            Minecraft.getInstance().player.closeContainer();
            Minecraft.getInstance().stop();
        });
    }

    private static void unusedTail() {
        then(10, () -> onServer(player -> {
            var inventory = player.getInventory();
            inventory.clearContent();
            for (int i = 0; i < Names.ITEMS.size(); i++) {
                inventory.setItem(i, new ItemStack(ModContent.items().get(Names.ITEMS.get(i))));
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
