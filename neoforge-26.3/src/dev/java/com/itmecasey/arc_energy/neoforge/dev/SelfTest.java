package com.itmecasey.arc_energy.neoforge.dev;

import com.itmecasey.arc_energy.Config;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Names;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.arc_energy.machine.InfuserBlockEntity;
import com.itmecasey.arc_energy.machine.MachineBlockEntity;
import com.itmecasey.arc_energy.multiblock.BusBlockEntity;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.multiblock.PartBlock;
import com.itmecasey.arc_energy.pylon.PylonBlock;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.itmecasey.arc_energy.script.ArcEnergyApi;
import com.itmecasey.arcdriller.Augments;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations.Entry;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Headless self test: real structures, machines and pylons on a real server. Prints SELFTEST lines and stops the server. */
public final class SelfTest {
    private static int failures;
    private static Block battery;
    private static BlockEntityType<BatteryEntity> batteryType;

    private SelfTest() {
    }

    public static final class BatteryBlock extends Block implements EntityBlock {
        BatteryBlock(Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new BatteryEntity(pos, state);
        }
    }

    public static final class BatteryEntity extends BlockEntity {
        final BarelyCoreBattery store = new BarelyCoreBattery(500_000_000, 500_000_000, 0, () -> {
        });

        BatteryEntity(BlockPos pos, BlockState state) {
            super(batteryType, pos, state);
        }
    }

    private static Block battery() {
        if (battery == null) {
            battery = new BatteryBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("arc_energy", "test_battery"))));
        }
        return battery;
    }

    private static synchronized BlockEntityType<BatteryEntity> type() {
        if (batteryType == null) {
            batteryType = BarelyCoreRegistrations.blockEntityType(BatteryEntity::new, battery());
        }
        return batteryType;
    }

    public static void install() {
        BarelyCoreRegistrations.registerAll(Registries.BLOCK, List.of(new Entry<>("arc_energy", "test_battery", id -> battery())));
        List<Entry<BlockEntityType<?>>> types = List.of(new Entry<>("arc_energy", "test_battery", id -> type()));
        BarelyCoreRegistrations.registerAll(Registries.BLOCK_ENTITY_TYPE, types);
        BarelyCoreStorages.exposeEnergy(SelfTest::type, (entity, side) -> entity.store);
        BarelyCoreEvents.serverStarted(SelfTest::run);
    }

    private static void check(String name, boolean ok) {
        if (!ok) {
            failures++;
        }
        System.out.println("SELFTEST " + (ok ? "PASS " : "FAIL ") + name);
    }

    private static void run(MinecraftServer server) {
        failures = 0;
        try {
            ServerLevel level = server.overworld();
            for (int x = -2; x <= 4; x++) {
                for (int z = -2; z <= 4; z++) {
                    level.getChunk(x, z);
                }
            }
            content(server);
            machines(level);
            reactor(level);
            capacitor(level);
            substation(level);
            blueprint(level);
            pylon(level);
            scripting(level);
            brokenPylons(level);
            sizeLimits(level);
            viewerRecipes(server);
        } catch (Throwable t) {
            t.printStackTrace();
            check("self test threw " + t, false);
        }
        System.out.println("SELFTEST DONE failures=" + failures);
        server.halt(false);
    }

    private static Block block(String name) {
        return ModContent.blocks().get(name);
    }

    private static ItemStack stack(String name, int count) {
        return new ItemStack(ModContent.items().get(name), count);
    }

    private static void content(MinecraftServer server) {
        for (String name : Names.ITEMS) {
            check("item " + name + " is registered", net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(ModContent.id(name)));
        }
        String[] recipes = {"arc_pulverizer", "resonance_refiner", "arc_infuser", "empty_arc_fuel_rod", "reactor_casing", "arc_glass", "coil_core", "stabilizer_frame", "matrix_bus",
                "reactor_controller", "capacitor_controller", "substation_controller", "pylon_base", "pylon_mast", "pylon_crown", "pylon_linker", "guide_book",
                "astrite_dust_from_ore", "resonite_dust_from_ore", "astrite_dust_from_slag", "charged_arc_fuel_rod", "resonite_dust_from_slag",
                "astrite_steel_ingot", "resonite_alloy_ingot", "voltite_alloy_ingot", "heliox_alloy_ingot", "arcsteel_ingot", "arc_glass_infused"};
        for (String recipe : recipes) {
            check("recipe " + recipe, server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, ModContent.id(recipe))).isPresent());
        }
        check("config defaults", Config.maxSize.get() == 64 && Config.minSize.get() == 5 && Config.overheat.get() == Config.Overheat.SHUTDOWN);
    }

    private static MachineBlockEntity machine(ServerLevel level, BlockPos pos, String name) {
        level.setBlock(pos, block(name).defaultBlockState(), 3);
        return (MachineBlockEntity) level.getBlockEntity(pos);
    }

    private static void machines(ServerLevel level) {
        BlockPos at = new BlockPos(60, 120, 60);
        MachineBlockEntity pulverizer = machine(level, at, "arc_pulverizer");
        pulverizer.setItem(0, stack("astrite_ore", 2));
        pulverizer.battery().insert(1_000_000, false);
        for (int i = 0; i < 99; i++) {
            pulverizer.serverTick();
        }
        check("pulverizer is not done early", pulverizer.getItem(1).isEmpty());
        pulverizer.serverTick();
        check("pulverizer makes 2 astrite dust", pulverizer.getItem(1).is(ModContent.items().get("astrite_dust")) && pulverizer.getItem(1).getCount() == 2);
        check("pulverizer used the ore", pulverizer.getItem(0).getCount() == 1);
        check("pulverizer used energy", pulverizer.energy() < 1_000_000);

        MachineBlockEntity deepPulv = machine(level, at.east(12), "arc_pulverizer");
        deepPulv.setItem(0, stack("deepslate_astrite_ore", 1));
        deepPulv.battery().insert(1_000_000, false);
        for (int i = 0; i < 100; i++) {
            deepPulv.serverTick();
        }
        check("pulverizing deepslate astrite ore via c:ores tag makes 2 astrite dust",
                deepPulv.getItem(1).is(ModContent.items().get("astrite_dust")) && deepPulv.getItem(1).getCount() == 2);

        // Arc Infuser: 1 astrite_dust -> 400 mB -> infuses 2 iron ingots (200 mB each) into 2 astrite_steel_ingot
        BlockPos infPos = at.east(14);
        level.setBlock(infPos, block("arc_infuser").defaultBlockState(), 3);
        InfuserBlockEntity infuser = (InfuserBlockEntity) level.getBlockEntity(infPos);
        infuser.setItem(0, stack("astrite_dust", 1));
        infuser.setItem(1, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 2));
        infuser.battery().set(1_000_000);
        for (int i = 0; i < 210; i++) {
            infuser.serverTick();
        }
        check("infuser blends 1 astrite dust into 2 astrite steel ingots",
                infuser.getItem(2).is(ModContent.items().get("astrite_steel_ingot"))
                        && infuser.getItem(2).getCount() == 2
                        && infuser.infuseAmount() == 0);

        // Arcsteel from 400 mB Depleted Resonance Slag + 1 Netherite Ingot
        infuser.setItem(2, ItemStack.EMPTY);
        infuser.setItem(0, stack("depleted_resonance_slag", 1));
        infuser.setItem(1, new ItemStack(net.minecraft.world.item.Items.NETHERITE_INGOT, 1));
        for (int i = 0; i < 210; i++) {
            infuser.serverTick();
        }
        check("infuser turns slag + netherite ingot into arcsteel ingot",
                infuser.getItem(2).is(ModContent.items().get("arcsteel_ingot")) && infuser.infuseAmount() == 0);
        infuser.setItem(0, stack("astrite_dust", 1));
        infuser.serverTick();
        check("infuser loads 400 mB astrite before dump", infuser.infuseAmount() == 400);
        infuser.dumpInfusion();
        check("dumpInfusion clears internal infusion buffer", infuser.infuseAmount() == 0);

        // Scripting API checks (ModJS/KubeJS optional dependency safety)
        var api = new com.itmecasey.arc_energy.script.ArcEnergyApi("SELFTEST");
        check("script API exposes all 3 event names", api.events().equals(java.util.List.of("form", "link", "process")));
        check("script API config min_size matches", Integer.valueOf(5).equals(api.config("min_size")));
        check("script API lists 5 infusions", api.infusions().size() == 5);
        check("script API lists 3 pulverizing recipes", api.recipes("pulverizing").size() == 3);
        check("script API lists 2 refining recipes", api.recipes("refining").size() == 2);
        check("script API lists 6 infusing recipes", api.recipes("infusing").size() == 6);
        var infRead = api.read(level.dimension().identifier().toString(), infPos.getX(), infPos.getY(), infPos.getZ());
        check("script API read returns infuser fields",
                infRead != null && "arc_infuser".equals(infRead.get("kind")) && infRead.containsKey("infusion") && infRead.containsKey("infusionCapacity"));
        int[] fired = {0};
        check("script API registers process listener", api.on("process", e -> fired[0]++));
        check("script API rejects unknown event", !api.on("nope", e -> {}));
        com.itmecasey.arc_energy.script.ScriptEvents.fire("process", infPos, "arc_energy:arcsteel_ingot", 1);
        check("script API listener fires", fired[0] == 1);
        api.clearListeners();
        com.itmecasey.arc_energy.script.ScriptEvents.fire("process", infPos, "arc_energy:arcsteel_ingot", 1);
        check("script API clearListeners removes listener", fired[0] == 1);
        check("ModJsBridge install safely returns false without ModJS", !com.itmecasey.arc_energy.script.ModJsBridge.install());

        MachineBlockEntity fast = machine(level, at.east(2), "arc_pulverizer");
        fast.setItem(2, new ItemStack(Augments.chip("speed"), 5));
        fast.setItem(0, stack("resonite_ore", 1));
        fast.battery().insert(1_000_000, false);
        int ticks = 0;
        while (fast.getItem(1).isEmpty() && ticks < 200) {
            fast.serverTick();
            ticks++;
        }
        check("speed chip tier 5 pulverizes in " + Rules.machineTicks(100, 5) + " ticks", ticks == Rules.machineTicks(100, 5));

        MachineBlockEntity capacity = machine(level, at.east(4), "arc_pulverizer");
        capacity.setItem(4, new ItemStack(Augments.chip("capacity"), 3));
        check("capacity chip raises the buffer", capacity.capacity() == Rules.machineBuffer(3));

        MachineBlockEntity refiner = machine(level, at.east(6), "resonance_refiner");
        refiner.setItem(0, stack("resonite_dust", 1));
        refiner.setItem(1, stack("empty_arc_fuel_rod", 1));
        refiner.battery().set(1_000_000);
        for (int i = 0; i < 250; i++) {
            refiner.serverTick();
        }
        check("refiner makes a fuel rod from either order", refiner.getItem(2).is(ModContent.items().get("charged_arc_fuel_rod")));

        MachineBlockEntity bare = machine(level, at.east(8), "arc_pulverizer");
        bare.setItem(0, stack("astrite_ore", 1));
        for (int i = 0; i < 300; i++) {
            bare.serverTick();
        }
        check("a machine without energy does nothing", bare.getItem(1).isEmpty());
        check("a chip of the wrong kind is refused", !com.itmecasey.arc_energy.machine.ArcBlockEntity.fits(bare.kind, 2, new ItemStack(Augments.chip("range"))));
    }

    /** A hollow box of casing with a coil column in the middle. The controller and one bus are in the shell. */
    private static ControllerBlockEntity box(ServerLevel level, BlockPos min, int w, int h, int d, String controller) {
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                for (int z = 0; z < d; z++) {
                    boolean shell = x == 0 || y == 0 || z == 0 || x == w - 1 || y == h - 1 || z == d - 1;
                    BlockPos pos = min.offset(x, y, z);
                    level.setBlock(pos, shell ? block("reactor_casing").defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        BlockPos middle = min.offset(w / 2, h / 2, d / 2);
        level.setBlock(middle, block("coil_core").defaultBlockState(), 3);
        level.setBlock(middle.above(), block("coil_core").defaultBlockState(), 3);
        level.setBlock(middle.below(), block("coil_core").defaultBlockState(), 3);
        level.setBlock(middle.west(), block("stabilizer_frame").defaultBlockState(), 3);
        level.setBlock(min.offset(w / 2, h / 2, 0), block(controller).defaultBlockState(), 3);
        level.setBlock(min.offset(w / 2, h / 2, d - 1), block("matrix_bus").defaultBlockState(), 3);
        level.setBlock(min.offset(w / 2 + 1, h / 2, 0), block("arc_glass").defaultBlockState(), 3);
        return (ControllerBlockEntity) level.getBlockEntity(min.offset(w / 2, h / 2, 0));
    }

    private static void reactor(ServerLevel level) {
        BlockPos min = new BlockPos(0, 100, 0);
        ControllerBlockEntity reactor = box(level, min, 5, 5, 5, "reactor_controller");
        reactor.scanNow();
        check("a 5x5x5 reactor forms", reactor.formed() && reactor.status() == ControllerBlockEntity.OK);
        check("the box is measured", reactor.min().equals(min) && reactor.max().equals(min.offset(4, 4, 4)));
        check("the parts switch to formed", level.getBlockState(min).getValue(PartBlock.FORMED)
                && level.getBlockState(min.offset(2, 2, 2)).getValue(PartBlock.FORMED));
        BlockPos coilPos = min.offset(2, 2, 2);
        BlockState coilState = level.getBlockState(coilPos);
        check("formed coil core lets light and glow pass through",
                !coilState.isCollisionShapeFullBlock(level, coilPos) && coilState.getLightDampening() == 0);
        BlockPos framePos = min.offset(1, 2, 2);
        BlockState frameState = level.getBlockState(framePos);
        check("formed stabilizer frame lets light and glow pass through",
                !frameState.isCollisionShapeFullBlock(level, framePos) && frameState.getLightDampening() == 0);
        BlockPos glassPos = min.offset(3, 2, 0);
        BlockState glassState = level.getBlockState(glassPos);
        check("formed arc glass blocks movement without glow boxing",
                !glassState.isCollisionShapeFullBlock(level, glassPos)
                        && !glassState.getCollisionShape(level, glassPos).isEmpty()
                        && glassState.getLightDampening() == 0);
        check("formed casing remains full block for wall glow",
                level.getBlockState(min).isCollisionShapeFullBlock(level, min));
        check("the bus is found", reactor.buses().size() == 1);
        check("the window of the glass is found", reactor.windows()[0 * 4 + 2] > reactor.windows()[0 * 4] || reactor.windows()[2 * 4] >= 0
                || java.util.Arrays.stream(reactor.windows()).anyMatch(v -> v >= 0));
        check("a reactor holds what its buses hold", reactor.capacity() == Rules.BUS_BUFFER);

        reactor.setItem(0, stack("charged_arc_fuel_rod", 5));
        BusBlockEntity bus = (BusBlockEntity) level.getBlockEntity(reactor.buses().get(0));
        for (int i = 0; i < 20; i++) {
            reactor.serverTick();
        }
        long expected = Rules.generation(3, 5, 5, 5, false);
        check("the reactor makes FE from a rod", bus.battery().amount() > expected * 15);
        check("a burning rod leaves slag", reactor.getItem(3).is(ModContent.items().get("depleted_resonance_slag")));
        check("the reactor's rate is size and coils", reactor.rate() == expected);

        // heat: keep the bus empty so it keeps burning until it overheats
        int ticks = 0;
        while (reactor.status() != ControllerBlockEntity.OVERHEATED && ticks < 6000) {
            bus.battery().set(0);
            if (reactor.getItem(0).isEmpty()) {
                reactor.setItem(0, stack("charged_arc_fuel_rod", 5));
            }
            reactor.serverTick();
            ticks++;
        }
        check("an uncooled reactor shuts down at full heat", reactor.status() == ControllerBlockEntity.OVERHEATED);
        long before = bus.battery().amount();
        reactor.serverTick();
        check("a shut down reactor makes no power", bus.battery().amount() == before);

        // break a casing: the structure falls back to loose blocks
        level.setBlock(min.offset(1, 0, 0), Blocks.AIR.defaultBlockState(), 3);
        reactor.scanNow();
        check("a hole in the shell unforms it", !reactor.formed() && reactor.status() == ControllerBlockEntity.BAD_SHELL);
        check("the parts show again", !level.getBlockState(min).getValue(PartBlock.FORMED));
        level.setBlock(min.offset(1, 0, 0), block("reactor_casing").defaultBlockState(), 3);
        level.setBlock(min.offset(2, 2, 2), block("reactor_casing").defaultBlockState(), 3);
        reactor.scanNow();
        check("a casing inside the box is refused", !reactor.formed() && reactor.status() == ControllerBlockEntity.BAD_INTERIOR);
        level.setBlock(min.offset(2, 2, 2), block("coil_core").defaultBlockState(), 3);
        reactor.scanNow();
        check("fixing it forms it again", reactor.formed());

        BlockPos small = new BlockPos(0, 100, 20);
        ControllerBlockEntity tiny = box(level, small, 4, 4, 4, "reactor_controller");
        tiny.scanNow();
        check("a 4x4x4 box smaller than 5 is refused", !tiny.formed() && tiny.status() == ControllerBlockEntity.BAD_SIZE);

        BlockPos evenW = new BlockPos(0, 100, 30);
        ControllerBlockEntity even = box(level, evenW, 6, 5, 5, "reactor_controller");
        even.scanNow();
        check("an even-width 6x5x5 box is refused", !even.formed() && even.status() == ControllerBlockEntity.BAD_SIZE);

        BlockPos tallEvenH = new BlockPos(20, 100, 30);
        ControllerBlockEntity tall = box(level, tallEvenH, 5, 6, 5, "reactor_controller");
        tall.scanNow();
        check("a 5x6x5 box with odd width and depth forms", tall.formed() && tall.status() == ControllerBlockEntity.OK);

        BlockPos flat = new BlockPos(0, 100, 40);
        ControllerBlockEntity two = box(level, flat, 5, 2, 5, "reactor_controller");
        two.scanNow();
        check("a box thinner than 5 is refused", !two.formed() && two.status() == ControllerBlockEntity.BAD_SIZE);
    }

    private static void capacitor(ServerLevel level) {
        BlockPos min = new BlockPos(20, 100, 0);
        ControllerBlockEntity capacitor = box(level, min, 5, 5, 5, "capacitor_controller");
        capacitor.scanNow();
        check("a capacitor forms", capacitor.formed());
        long capacity = Rules.capacity(3, 5, 5, 5);
        check("a capacitor holds 50M FE a coil, more in a big box", capacitor.capacity() == capacity);
        BusBlockEntity bus = (BusBlockEntity) level.getBlockEntity(capacitor.buses().get(0));
        bus.setOutput(false);
        for (int i = 0; i < 10; i++) {
            bus.battery().insert(100_000, false);
            capacitor.serverTick();
        }
        check("an input bus fills the capacitor", capacitor.energy() == 1_000_000);
        bus.setOutput(true);
        capacitor.serverTick();
        check("an output bus gives it back", bus.battery().amount() > 0 && capacitor.energy() < 1_000_000);
    }

    private static ControllerBlockEntity buildSubstation(ServerLevel level, BlockPos min, int size, boolean fillCoils) {
        for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
                for (int z = 0; z < size; z++) {
                    boolean shell = x == 0 || y == 0 || z == 0 || x == size - 1 || y == size - 1 || z == size - 1;
                    BlockPos pos = min.offset(x, y, z);
                    level.setBlock(pos, shell ? block("reactor_casing").defaultBlockState()
                            : (fillCoils ? block("coil_core").defaultBlockState() : Blocks.AIR.defaultBlockState()), 3);
                }
            }
        }
        BlockPos ctrlPos = min;
        BlockPos busPos = min.offset(size - 1, 0, 0);
        level.setBlock(ctrlPos, block("substation_controller").defaultBlockState(), 3);
        level.setBlock(busPos, block("matrix_bus").defaultBlockState(), 3);
        ControllerBlockEntity sub = (ControllerBlockEntity) level.getBlockEntity(ctrlPos);
        sub.scanNow();
        return sub;
    }

    private static void substation(ServerLevel level) {
        ControllerBlockEntity s2 = buildSubstation(level, new BlockPos(0, 100, 60), 2, false);
        check("a 2x2x2 substation forms with 0 coils", s2.formed() && s2.capacity() == Rules.substationBuffer(0));

        ControllerBlockEntity s3 = buildSubstation(level, new BlockPos(6, 100, 60), 3, true);
        check("a 3x3x3 substation forms with 1 coil", s3.formed() && s3.capacity() == Rules.substationBuffer(1));

        ControllerBlockEntity s4 = buildSubstation(level, new BlockPos(12, 100, 60), 4, true);
        check("a 4x4x4 substation forms with 8 coils", s4.formed() && s4.capacity() == Rules.substationBuffer(8));

        ControllerBlockEntity s5 = buildSubstation(level, new BlockPos(20, 100, 60), 5, true);
        check("a 5x5x5 substation is refused", !s5.formed() && s5.status() == ControllerBlockEntity.BAD_SIZE);

        // End-to-end: Pylon -> casing block lookup -> Substation -> Matrix Bus -> adjacent BatteryEntity
        s3.serverTick(); // registers in LOADED
        ControllerBlockEntity found = ControllerBlockEntity.substationAt(level, new BlockPos(6, 102, 62));
        check("substationAt finds controller from any shell block", found == s3);
        BatteryEntity outBat = target(level, new BlockPos(9, 100, 60)); // adjacent to bus at (8, 100, 60)
        PylonBlockEntity feed = pylon(level, new BlockPos(1, 100, 61), 2);
        check("pylon links to substation", feed.toggle(found.getBlockPos()) == 0);
        feed.battery().set(1_000_000);
        for (int i = 0; i < 20; i++) {
            feed.serverTick();
            s3.serverTick();
        }
        check("power flows pylon -> substation -> bus -> battery", outBat.store.amount() > 0);
    }

    private static void blueprint(ServerLevel level) {
        // Placed on solid block -> yOffset == 0
        BlockPos base = new BlockPos(-10, 100, 60);
        level.setBlock(base.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(base, block("reactor_controller").defaultBlockState(), 3);
        ControllerBlockEntity onGround = (ControllerBlockEntity) level.getBlockEntity(base);
        onGround.onPlaced(level, base);
        check("reactor controller on solid ground uses yOffset 0", onGround.guideYOffset() == 0 && onGround.guideEnabled());

        // Placed on casing -> yOffset == 1
        BlockPos aboveCasing = new BlockPos(-16, 101, 60);
        level.setBlock(aboveCasing.below(), block("reactor_casing").defaultBlockState(), 3);
        level.setBlock(aboveCasing, block("reactor_controller").defaultBlockState(), 3);
        ControllerBlockEntity raised = (ControllerBlockEntity) level.getBlockEntity(aboveCasing);
        raised.onPlaced(level, aboveCasing);
        check("reactor controller on casing uses yOffset 1", raised.guideYOffset() == 1);

        // Substation controller -> always yOffset == 0
        BlockPos subPos = new BlockPos(-22, 101, 60);
        level.setBlock(subPos.below(), block("reactor_casing").defaultBlockState(), 3);
        level.setBlock(subPos, block("substation_controller").defaultBlockState(), 3);
        ControllerBlockEntity sub = (ControllerBlockEntity) level.getBlockEntity(subPos);
        sub.onPlaced(level, subPos);
        check("substation controller always uses yOffset 0", sub.guideYOffset() == 0);

        // Breaking a formed multiblock keeps its exact repair snapshot and enables repair ghosts
        ControllerBlockEntity s3 = buildSubstation(level, new BlockPos(-30, 100, 60), 3, true);
        check("repair test substation forms", s3.formed());
        s3.serverTick(); // register in LOADED
        BlockPos breakAt = new BlockPos(-30, 102, 60);
        level.setBlock(breakAt, Blocks.AIR.defaultBlockState(), 3);
        check("breaking a block unforms and keeps repair snapshot",
                !s3.formed() && s3.hasRepairSnapshot() && s3.guideEnabled()
                        && s3.activePlan().minX() == -30 && s3.activePlan().w() == 3);

        // Re-placing the broken block triggers fast rescan and re-forms
        level.setBlock(breakAt, block("reactor_casing").defaultBlockState(), 3);
        for (int i = 0; i < 6; i++) {
            s3.serverTick();
        }
        check("replacing the broken block re-forms the multiblock", s3.formed());
    }

    private static PylonBlockEntity pylon(ServerLevel level, BlockPos base, int masts) {
        level.setBlock(base, block("pylon_base").defaultBlockState(), 3);
        for (int i = 1; i <= masts; i++) {
            level.setBlock(base.above(i), block("pylon_mast").defaultBlockState(), 3);
        }
        level.setBlock(base.above(masts + 1), block("pylon_crown").defaultBlockState(), 3);
        PylonBlockEntity entity = (PylonBlockEntity) level.getBlockEntity(base);
        entity.check();
        return entity;
    }

    private static BatteryEntity target(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, battery().defaultBlockState(), 3);
        return (BatteryEntity) level.getBlockEntity(pos);
    }

    private static void pylon(ServerLevel level) {
        BlockPos base = new BlockPos(40, 100, 0);
        PylonBlockEntity pylon = pylon(level, base, 3);
        check("a pylon forms from base, masts and crown", pylon.masts() == 3 && level.getBlockState(base.above()).getValue(PylonBlock.FORMED));
        check("a bare pylon reaches 12 blocks", pylon.range() == 12);
        check("the height does not change the numbers", pylon(level, new BlockPos(50, 100, 0), 12).range() == 12);
        check("a block of a pylon finds its base", PylonBlock.baseOf(level, base.above(2)) == pylon);

        BatteryEntity near = target(level, base.offset(8, 0, 0));
        BatteryEntity far = target(level, base.offset(14, 0, 0));
        check("a far target is refused", pylon.toggle(far.getBlockPos()) == 2);
        check("a near target links", pylon.toggle(near.getBlockPos()) == 0);
        check("a bare pylon has one link", pylon.toggle(base.offset(0, 0, 8)) == 3);
        pylon.battery().set(1_000_000);
        for (int i = 0; i < 20; i++) {
            pylon.serverTick();
        }
        check("the pylon sends FE to its target", near.store.amount() > 0);
        check("no more than the speed allows", near.store.amount() <= 20 * Rules.pylonRate(0));
        check("nothing goes to an unlinked block", far.store.amount() == 0);

        pylon.setItem(0, new ItemStack(Augments.chip("range"), 3));
        check("range chips reach further", pylon.range() == Rules.pylonRange(3));
        check("a full pylon still refuses a second link", pylon.toggle(far.getBlockPos()) == 3);
        pylon.setItem(4, new ItemStack(Augments.chip("parallel"), 5));
        check("parallel chips add links", Rules.pylonLinks(5) == 6 && pylon.toggle(base.offset(0, 0, 8)) == 0);
        check("so the far target links now that range allows it", pylon.toggle(far.getBlockPos()) == 0);
        pylon.setItem(2, new ItemStack(Augments.chip("capacity"), 5));
        check("capacity chips enlarge the buffer", pylon.capacity() == Rules.pylonBuffer(5));
        pylon.setItem(1, new ItemStack(Augments.chip("speed"), 5));
        pylon.battery().set(100_000_000);
        int before = near.store.amount();
        pylon.serverTick();
        check("speed chips raise the rate", near.store.amount() - before > Rules.pylonRate(0) / 3);
        check("a linked block can be unlinked", pylon.toggle(near.getBlockPos()) == 1);

        level.setBlock(base.above(2), Blocks.AIR.defaultBlockState(), 3);
        pylon.check();
        check("a broken pylon stops", pylon.masts() == 0);
        PylonBlockEntity fresh = pylon(level, new BlockPos(70, 100, 0), 1);
        fresh.battery().set(1_000_000);
        BatteryEntity t = target(level, new BlockPos(75, 100, 0));
        fresh.toggle(t.getBlockPos());
        pylon.serverTick();
        fresh.serverTick();
        check("a minimum pylon (1 mast) works", t.store.amount() > 0);

        PylonBlockEntity pA = pylon(level, new BlockPos(90, 100, 0), 3);
        PylonBlockEntity pB = pylon(level, new BlockPos(98, 100, 0), 8);
        check("two pylons link across heights", pA.toggle(pB.getBlockPos()) == 0);
        pB.battery().set(1_000_000);
        for (int i = 0; i < 20; i++) {
            pA.serverTick();
            pB.serverTick();
        }
        check("pylon link transfers power in reverse direction", pA.energy() > 0);
        check("either pylon can unlink a pylon pair", pB.toggle(pA.getBlockPos()) == 1 && pA.links().isEmpty());

        BlockPos busPos = new BlockPos(106, 100, 0);
        level.setBlock(busPos, block("matrix_bus").defaultBlockState(), 3);
        BusBlockEntity outBus = (BusBlockEntity) level.getBlockEntity(busPos);
        outBus.setOutput(true);
        outBus.battery().set(500_000);
        PylonBlockEntity pC = pylon(level, new BlockPos(112, 100, 0), 2);
        check("pylon links to an output bus", pC.toggle(busPos) == 0);
        for (int i = 0; i < 20; i++) {
            pC.serverTick();
        }
        check("pylon pulls FE from a linked output bus", pC.energy() > 0);

        PylonBlockEntity t1 = pylon(level, new BlockPos(90, 100, 20), 12);
        PylonBlockEntity t2 = pylon(level, new BlockPos(100, 100, 20), 12);
        check("tall pylons measure range crown to crown", t1.toggle(t2.getBlockPos()) == 0);
    }

    private static void scripting(ServerLevel level) {
        Object read = new ArcEnergyApi("SERVER").read("minecraft:overworld", 40, 100, 0);
        check("scripts can read a pylon", read instanceof java.util.Map<?, ?> m && "pylon_base".equals(m.get("kind")));
        int[] heard = {0};
        new ArcEnergyApi("SERVER").on("link", event -> heard[0]++);
        PylonBlockEntity pylon = (PylonBlockEntity) level.getBlockEntity(new BlockPos(70, 100, 0));
        BlockPos known = pylon.links().get(0);
        pylon.toggle(known);
        pylon.toggle(known);
        check("scripts hear links", heard[0] == 1);
    }

    /** Parts left over from a broken pylon show themselves again, and links to destroyed blocks go away. */
    private static void brokenPylons(ServerLevel level) {
        BlockPos a = new BlockPos(0, 100, 70);
        PylonBlockEntity broken = pylon(level, a, 3);
        PylonBlockEntity other = pylon(level, a.offset(6, 0, 0), 3);
        check("pylons to break link", other.toggle(a) == 0);
        level.setBlock(a, Blocks.AIR.defaultBlockState(), 3);
        check("breaking the base unforms every part above it", loose(level, a, 1, 4));
        run(other, 11);
        check("a link to a destroyed pylon goes away", other.links().isEmpty());
        pylon(level, a, 3);
        check("the freed link can be used again", other.toggle(a) == 0);

        level.setBlock(a.above(2), Blocks.AIR.defaultBlockState(), 3);
        broken = (PylonBlockEntity) level.getBlockEntity(a);
        check("breaking a mast unforms the parts above it", loose(level, a, 3, 4));
        run(broken, 11);
        run(other, 11);
        check("the rest of the pylon unforms too", broken.masts() == 0 && loose(level, a, 0, 1));
        check("a pylon being rebuilt keeps the link to it", other.links().equals(List.of(a)));
        level.setBlock(a.above(2), block("pylon_mast").defaultBlockState(), 3);
        run(broken, 11);
        check("a rebuilt pylon forms again", broken.masts() == 3 && level.getBlockState(a.above(4)).getValue(PylonBlock.FORMED));

        PylonBlockEntity own = pylon(level, new BlockPos(0, 100, 80), 2);
        BlockPos sink = own.getBlockPos().offset(5, 0, 0);
        target(level, sink);
        own.toggle(sink);
        level.setBlock(own.getBlockPos().above(3), Blocks.AIR.defaultBlockState(), 3);
        run(own, 11);
        check("a pylon without its crown keeps its own links", own.masts() == 0 && own.links().equals(List.of(sink)));
        level.setBlock(sink, Blocks.STONE.defaultBlockState(), 3);
        run(own, 11);
        check("a link to a replaced block goes away", own.links().isEmpty());

        BlockPos orphan = new BlockPos(0, 100, 90);
        BlockState mast = block("pylon_mast").defaultBlockState().setValue(PylonBlock.FORMED, true);
        level.setBlock(orphan, mast, 3);
        level.setBlock(orphan.above(), block("pylon_crown").defaultBlockState().setValue(PylonBlock.FORMED, true), 3);
        PylonBlockEntity whole = pylon(level, new BlockPos(4, 100, 90), 3);
        PylonBlock.showOrphans(level.getChunkAt(orphan));
        check("parts orphaned in an old world show again", loose(level, orphan, 0, 1));
        check("a whole pylon stays formed", level.getBlockState(whole.crown()).getValue(PylonBlock.FORMED));
    }

    private static void run(PylonBlockEntity pylon, int ticks) {
        for (int i = 0; i < ticks; i++) {
            pylon.serverTick();
        }
    }

    private static boolean loose(ServerLevel level, BlockPos base, int from, int to) {
        for (int i = from; i <= to; i++) {
            BlockState state = level.getBlockState(base.above(i));
            if (!(state.getBlock() instanceof PylonBlock) || state.getValue(PylonBlock.FORMED)) {
                return false;
            }
        }
        return true;
    }

    /** max_width, max_height and max_depth of -1 mean max_size in the Builder Helper too. */
    private static void sizeLimits(ServerLevel level) {
        BlockPos pos = new BlockPos(-10, 101, 80);
        level.setBlock(pos, block("reactor_controller").defaultBlockState(), 3);
        ControllerBlockEntity helper = (ControllerBlockEntity) level.getBlockEntity(pos);
        boolean sized;
        try {
            helper.applyBlueprint(true, true, 11, 9, 11, false);
            sized = helper.guideW() == 11 && helper.guideH() == 9 && helper.guideD() == 11;
        } catch (IllegalArgumentException e) {
            sized = false;
        }
        check("the Builder Helper takes 11x9x11 with the default limits", sized);
    }

    /** What a joining player gets sent. Fails when the class needs client code. */
    private static void viewerRecipes(MinecraftServer server) {
        boolean ok;
        try {
            ok = !com.itmecasey.arc_energy.compat.ViewerRecipes.collectPulverizing(server).isEmpty()
                    && !com.itmecasey.arc_energy.compat.ViewerRecipes.collectRefining(server).isEmpty()
                    && !com.itmecasey.arc_energy.compat.ViewerRecipes.collectInfusing(server).isEmpty();
        } catch (Throwable t) {
            t.printStackTrace();
            ok = false;
        }
        check("recipe viewer data is collected on a dedicated server", ok);
    }
}
