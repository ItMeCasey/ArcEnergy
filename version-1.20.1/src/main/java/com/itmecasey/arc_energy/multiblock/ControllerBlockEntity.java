package com.itmecasey.arc_energy.multiblock;

import com.itmecasey.arc_energy.Blueprint;
import com.itmecasey.arc_energy.Config;
import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.script.ScriptEvents;
import com.itmecasey.barelycore.api.compat.BarelyCoreEnergyStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Finds and checks the box its controller is part of, and runs it as a reactor or a capacitor matrix. */
public class ControllerBlockEntity extends ArcBlockEntity {
    public static final int OK = 0;
    public static final int CHECKING = 1;
    public static final int BAD_SIZE = 2;
    public static final int BAD_SHELL = 3;
    public static final int BAD_INTERIOR = 4;
    public static final int CONTROLLERS = 5;
    public static final int NO_COIL = 6;
    public static final int NO_BUS = 7;
    public static final int OVERHEATED = 8;

    public static final int FLOW_IDLE = 0;
    public static final int FLOW_CHARGING = 1;
    public static final int FLOW_DISCHARGING = 2;

    private static final Map<Level, Set<ControllerBlockEntity>> LOADED = new WeakHashMap<>();
    private static final int RESCAN_EVERY = 100;

    // the formed box, inclusive; null while there is none
    private BlockPos min;
    private BlockPos max;
    private int casings;
    private int coils;
    private int frames;
    private List<BlockPos> buses = List.of();
    /** Per face in Direction order: the merged window as u0, v0, u1, v1 in blocks from the box's min corner, or four -1. */
    private int[] windows = noWindows();

    /** What is at each place of the formed box: 0 air, 1 casing, 2 glass, 3 coil, 4 frame, 5 bus, 6 controller. x runs fastest, then z, then y. */
    private byte[] kinds = new byte[0];
    /** Monotonic counter incremented only when structure bounds, windows, or kinds contents change. */
    private int structureVersion;

    private Scan scan;
    private int wait = 5;
    private int status = CHECKING;
    private long stored;
    private long rate;
    private double fuel;
    private double heat;
    private int voltiteTicks;
    private int helioxTicks;
    private boolean tripped;
    private boolean running;
    private int flow;
    private int flowHold;
    private int substationHold;
    private long substationReceived;

    // Builder Helper blueprint settings and exact last-formed repair snapshot
    private boolean guideEnabled = true;
    private boolean guideFull;
    private int guideW;
    private int guideH;
    private int guideD;
    private int guideYOffset;
    private int guideVersion;
    private BlockPos lastMin;
    private BlockPos lastMax;
    private byte[] lastKinds = new byte[0];

    private final class SubstationInput implements BarelyCoreEnergyStorage {
        @Override
        public int amount() {
            return (int) Math.min(Integer.MAX_VALUE, stored);
        }

        @Override
        public int capacity() {
            return (int) Math.min(Integer.MAX_VALUE, ControllerBlockEntity.this.capacity());
        }

        @Override
        public int insert(int amount, boolean simulate) {
            if (kind != Kind.SUBSTATION || !formed() || amount <= 0) {
                return 0;
            }
            long room = Math.max(0L, ControllerBlockEntity.this.capacity() - stored);
            int take = (int) Math.min(amount, room);
            if (!simulate && take > 0) {
                stored += take;
                substationReceived += take;
                setChanged();
            }
            return take;
        }

        @Override
        public int extract(int amount, boolean simulate) {
            return 0;
        }
    }

    private final BarelyCoreEnergyStorage substationInput = new SubstationInput();
    private BarelyCoreBattery substationBuffer = new BarelyCoreBattery(Rules.BUS_BUFFER, Integer.MAX_VALUE, 0, this::setChanged);

    public BarelyCoreBattery substationBuffer() {
        return substationBuffer;
    }

    public ControllerBlockEntity(Kind kind, BlockPos pos, BlockState state) {
        super(kind == Kind.CAPACITOR ? ModContent.capacitorType() : kind == Kind.SUBSTATION ? ModContent.substationType() : ModContent.reactorType(),
                kind, pos, state);
        if (kind == Kind.SUBSTATION) {
            guideW = Rules.SUBSTATION_MIN;
            guideH = Rules.SUBSTATION_MIN;
            guideD = Rules.SUBSTATION_MIN;
        } else {
            guideW = 5;
            guideH = 5;
            guideD = 5;
        }
    }

    public boolean guideEnabled() {
        return guideEnabled;
    }

    public boolean guideFull() {
        return guideFull;
    }

    public int guideW() {
        return guideW;
    }

    public int guideH() {
        return guideH;
    }

    public int guideD() {
        return guideD;
    }

    public int guideYOffset() {
        return guideYOffset;
    }

    public int guideVersion() {
        return guideVersion;
    }

    public boolean hasRepairSnapshot() {
        return lastMin != null && lastMax != null && lastKinds.length > 0;
    }

    /** Returns the blueprint byte kind for any world BlockState (0 air, 1..6 part, -1 other). */
    public static byte partKindOf(BlockState state) {
        if (state.isAir()) {
            return Blueprint.AIR;
        }
        if (state.getBlock() instanceof PartBlock pb) {
            return switch (pb.part) {
                case CASING -> Blueprint.CASING;
                case GLASS -> Blueprint.GLASS;
                case COIL -> Blueprint.COIL;
                case FRAME -> Blueprint.FRAME;
                case BUS -> Blueprint.BUS;
                case REACTOR, CAPACITOR, SUBSTATION -> Blueprint.CONTROLLER;
            };
        }
        return Blueprint.OTHER;
    }

    public void onPlaced(Level level, BlockPos pos) {
        if (kind == Kind.SUBSTATION) {
            guideYOffset = 0;
        } else {
            BlockState below = level.getBlockState(pos.below());
            guideYOffset = (below.getBlock() instanceof PartBlock || below.isAir() || below.canBeReplaced()) ? 1 : 0;
        }
        guideEnabled = true;
        guideVersion++;
        sync();
    }

    public void applyBlueprint(boolean enabled, boolean full, int w, int h, int d, boolean clearRepair) {
        int[] clamped = Blueprint.clampSize(kind, w, h, d, Config.minSize.get(), Config.maxWidth.get(), Config.maxHeight.get(), Config.maxDepth.get());
        guideEnabled = enabled;
        guideFull = full;
        guideW = clamped[0];
        guideH = clamped[1];
        guideD = clamped[2];
        if (clearRepair) {
            lastMin = null;
            lastMax = null;
            lastKinds = new byte[0];
        }
        guideVersion++;
        if (min == null) {
            wait = 1;
        }
        sync();
    }

    /** Optimistic client-side update so BlueprintScreen sliders/toggles reflect immediately while the packet is in flight. */
    public void applyBlueprintClient(boolean enabled, boolean full, int w, int h, int d, boolean clearRepair) {
        int[] clamped = Blueprint.clampSize(kind, w, h, d, Config.minSize.get(), Config.maxWidth.get(), Config.maxHeight.get(), Config.maxDepth.get());
        guideEnabled = enabled;
        guideFull = full;
        guideW = clamped[0];
        guideH = clamped[1];
        guideD = clamped[2];
        if (clearRepair) {
            lastMin = null;
            lastMax = null;
            lastKinds = new byte[0];
        }
        guideVersion++;
    }

    public void requestScan() {
        if (!formed() && scan == null) {
            wait = 1;
        }
    }

    /** Active target plan: exact last-formed repair snapshot when present, otherwise generated blueprint from facing. */
    public Blueprint.Plan activePlan() {
        if (hasRepairSnapshot()) {
            int w = lastMax.getX() - lastMin.getX() + 1;
            int h = lastMax.getY() - lastMin.getY() + 1;
            int d = lastMax.getZ() - lastMin.getZ() + 1;
            return Blueprint.fromSnapshot(lastMin.getX(), lastMin.getY(), lastMin.getZ(), w, h, d, lastKinds);
        }
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(ControllerBlock.FACING) ? state.getValue(ControllerBlock.FACING) : Direction.NORTH;
        int dir = switch (facing) {
            case SOUTH -> Blueprint.SOUTH;
            case WEST -> Blueprint.WEST;
            case EAST -> Blueprint.EAST;
            default -> Blueprint.NORTH;
        };
        int minSize = kind == Kind.SUBSTATION ? Rules.SUBSTATION_MIN : 5;
        int gw = Math.max(minSize, guideW);
        int gh = Math.max(minSize, guideH);
        int gd = Math.max(minSize, guideD);
        return Blueprint.generate(kind, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), dir, gw, gh, gd, guideYOffset);
    }

    public BarelyCoreEnergyStorage substationInput() {
        return substationInput;
    }

    /** Returns the formed substation controller whose box contains {@code pos}, or null. */
    public static ControllerBlockEntity substationAt(Level level, BlockPos pos) {
        Set<ControllerBlockEntity> set = LOADED.get(level);
        if (set == null) {
            return null;
        }
        for (ControllerBlockEntity c : set) {
            if (!c.isRemoved() && c.kind == Kind.SUBSTATION && c.formed() && c.contains(pos)) {
                return c;
            }
        }
        return null;
    }

    /** World-space center of the Substation roof ceramic arrester orb (where Pylon arcs land). */
    public net.minecraft.world.phys.Vec3 receiverPoint() {
        if (min == null) {
            return net.minecraft.world.phys.Vec3.atCenterOf(worldPosition).add(0, 1.5, 0);
        }
        return new net.minecraft.world.phys.Vec3(
                (min.getX() + max.getX() + 1) * 0.5,
                max.getY() + 2.55,
                (min.getZ() + max.getZ() + 1) * 0.5);
    }

    public BlockPos receiverBlock() {
        return BlockPos.containing(receiverPoint());
    }

    private static int[] noWindows() {
        int[] out = new int[24];
        java.util.Arrays.fill(out, -1);
        return out;
    }

    public boolean formed() {
        return min != null;
    }

    public BlockPos min() {
        return min;
    }

    public BlockPos max() {
        return max;
    }

    public List<BlockPos> buses() {
        return buses;
    }

    public int[] windows() {
        return windows;
    }

    public byte[] kinds() {
        return kinds;
    }

    public int structureVersion() {
        return structureVersion;
    }

    public boolean running() {
        return running;
    }

    public int status() {
        return status;
    }

    public int flow() {
        return flow;
    }

    /** Curved 0..8 charge bar reading for the Capacitor Matrix so even small early-game charge reads visibly. */
    public int chargeLevel() {
        if (kind != Kind.CAPACITOR || stored <= 0) {
            return 0;
        }
        long cap = capacity();
        if (cap <= 0) {
            return 0;
        }
        double fill = com.itmecasey.arc_energy.Java17.clamp((double) stored / cap, 0.0, 1.0);
        if (fill >= 0.95) {
            return 8;
        }
        return Math.min(7, 1 + (int) Math.floor(Math.pow(fill, 0.35) * 7.0));
    }

    public double heat() {
        return heat;
    }

    /** Forge asks the block entity for this: the whole machine is drawn from the controller. */
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        if (min != null) {
            return new net.minecraft.world.phys.AABB(min.getX() - 1, min.getY() - 1, min.getZ() - 1,
                    max.getX() + 2, max.getY() + (kind == Kind.CAPACITOR || kind == Kind.SUBSTATION ? 4 : 3), max.getZ() + 2);
        }
        if (guideEnabled || hasRepairSnapshot()) {
            Blueprint.Plan plan = activePlan();
            return new net.minecraft.world.phys.AABB(plan.minX() - 1, plan.minY() - 1, plan.minZ() - 1,
                    plan.minX() + plan.w() + 1, plan.minY() + plan.h() + 1, plan.minZ() + plan.d() + 1);
        }
        return new net.minecraft.world.phys.AABB(worldPosition);
    }

    public int coils() {
        return coils;
    }

    static void partRemoved(ServerLevel level, BlockPos pos) {
        Set<ControllerBlockEntity> set = LOADED.get(level);
        if (set == null) {
            return;
        }
        for (ControllerBlockEntity controller : List.copyOf(set)) {
            if (!controller.isRemoved() && controller.contains(pos)) {
                controller.unform();
            }
        }
    }

    static void partPlaced(ServerLevel level, BlockPos pos) {
        Set<ControllerBlockEntity> set = LOADED.get(level);
        if (set == null) {
            return;
        }
        for (ControllerBlockEntity controller : List.copyOf(set)) {
            if (!controller.isRemoved() && !controller.formed()) {
                Blueprint.Plan plan = controller.activePlan();
                if (plan.contains(pos.getX(), pos.getY(), pos.getZ(), 1)) {
                    controller.wait = Math.min(controller.wait, 1);
                }
            }
        }
    }

    private boolean contains(BlockPos pos) {
        return min != null && pos.getX() >= min.getX() && pos.getX() <= max.getX() && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    private void unform() {
        if (min == null) {
            return;
        }
        BlockPos a = min;
        BlockPos b = max;
        min = max = null;
        buses = List.of();
        windows = noWindows();
        kinds = new byte[0];
        structureVersion++;
        guideEnabled = true;
        guideVersion++;
        running = false;
        rate = 0;
        status = CHECKING;
        scan = null;
        wait = 10;
        for (BlockPos pos : BlockPos.betweenClosed(a, b)) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof PartBlock && state.getValue(PartBlock.FORMED)) {
                level.setBlock(pos, state.setValue(PartBlock.FORMED, false), Block.UPDATE_CLIENTS);
            }
        }
        sync();
    }

    public void preRemoveSideEffects() {
        if (level != null && !level.isClientSide) {
            unform();
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        Set<ControllerBlockEntity> set = LOADED.get(level);
        if (set != null) {
            set.remove(this);
        }
    }

    /** Checks the structure now, all at once. For the self test. */
    public void scanNow() {
        scan = new Scan();
        while (scan != null) {
            if (!stepScan(Integer.MAX_VALUE)) {
                return;
            }
        }
    }

    /** False when the scan has to wait for chunks to load. */
    private boolean stepScan(int budget) {
        Scan.Result result = scan.step(budget);
        if (result == Scan.Result.WORKING) {
            return true;
        }
        if (result == Scan.Result.UNLOADED) {
            scan = null;
            wait = 20;
            return false;
        }
        Scan done = scan;
        scan = null;
        wait = RESCAN_EVERY;
        if (done.error != OK) {
            unform();
            status = done.error;
            wait = 40;
            return true;
        }
        boolean wasFormed = min != null;
        boolean changed = !wasFormed || !done.min.equals(min) || !done.max.equals(max) || !done.buses.equals(buses)
                || !java.util.Arrays.equals(done.windows, windows) || !java.util.Arrays.equals(done.kinds, kinds);
        if (wasFormed && changed) {
            unform();
        }
        min = done.min;
        max = done.max;
        casings = done.casings;
        coils = done.coils;
        frames = done.frames;
        buses = done.buses;
        windows = done.windows;
        kinds = done.kinds;
        lastMin = done.min;
        lastMax = done.max;
        lastKinds = done.kinds.clone();
        guideW = done.max.getX() - done.min.getX() + 1;
        guideH = done.max.getY() - done.min.getY() + 1;
        guideD = done.max.getZ() - done.min.getZ() + 1;
        guideVersion++;
        for (BlockPos pos : done.parts) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof PartBlock && !state.getValue(PartBlock.FORMED)) {
                level.setBlock(pos, state.setValue(PartBlock.FORMED, true), Block.UPDATE_CLIENTS);
            }
        }
        status = tripped ? OVERHEATED : OK;
        if (changed) {
            structureVersion++;
            sync();
            ScriptEvents.fire("form", worldPosition, kind.block, coils);
        }
        return true;
    }

    @Override
    public void serverTick() {
        LOADED.computeIfAbsent(level, l -> Collections.newSetFromMap(new WeakHashMap<>())).add(this);
        if (scan != null) {
            stepScan(Config.blocksPerTick.get());
        } else if (--wait <= 0) {
            wait = RESCAN_EVERY;
            scan = new Scan();
        }
        boolean wasRunning = running;
        int wasCharge = chargeLevel();
        int wasFlow = flow;
        running = false;
        rate = 0;
        if (min != null) {
            if (kind == Kind.REACTOR) {
                reactor();
            } else if (kind == Kind.CAPACITOR) {
                capacitor();
            } else {
                substation();
            }
        }
        if (wasRunning != running || wasCharge != chargeLevel() || wasFlow != flow) {
            sync();
        }
    }

    private List<BusBlockEntity> busEntities() {
        List<BusBlockEntity> out = new ArrayList<>(buses.size());
        for (BlockPos pos : buses) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BusBlockEntity bus) {
                out.add(bus);
            }
        }
        return out;
    }

    private void reactor() {
        List<BusBlockEntity> ports = busEntities();
        long room = 0;
        for (BusBlockEntity bus : ports) {
            bus.setOutput(true);
            room += bus.battery().capacity() - bus.battery().amount();
        }
        int w = max.getX() - min.getX() + 1;
        int h = max.getY() - min.getY() + 1;
        int d = max.getZ() - min.getZ() + 1;
        boolean voltite = !items.get(1).isEmpty();
        boolean heliox = !items.get(2).isEmpty();
        double capacity = Rules.heatCapacity(casings);
        double cooling = Rules.cooling(frames);
        double made = Rules.heatMade(coils, voltite, heliox);
        Config.Overheat mode = Config.overheat.get();
        if (tripped && (mode != Config.Overheat.SHUTDOWN || heat <= capacity * 0.25)) {
            tripped = false;
            status = OK;
        }
        if (room > 0 && !tripped) {
            if (fuel <= 0) {
                ItemStack rod = items.get(0);
                ItemStack slag = items.get(3);
                if (!rod.isEmpty() && (slag.isEmpty() || slag.getCount() < slag.getMaxStackSize())) {
                    rod.shrink(1);
                    if (slag.isEmpty()) {
                        items.set(3, new ItemStack(ModContent.items().get("depleted_resonance_slag")));
                    } else {
                        slag.grow(1);
                    }
                    fuel += Rules.ROD_UNITS;
                }
            }
            if (fuel > 0) {
                double throttle = mode == Config.Overheat.THROTTLE ? Rules.throttle(heat / capacity, made, cooling) : 1;
                long produced = (long) (Rules.generation(coils, w, h, d, heliox) * throttle);
                long left = Math.min(produced, room);
                // a reactor whose ports are nearly full burns only for what fits
                double share = throttle * (produced == 0 ? 0 : (double) left / produced);
                fuel -= Rules.burn(coils, frames, voltite) * share;
                heat += made * share / 20;
                rate = left;
                for (BusBlockEntity bus : ports) {
                    int take = (int) Math.min(left, bus.battery().capacity() - bus.battery().amount());
                    bus.battery().set(bus.battery().amount() + take);
                    left -= take;
                }
                running = rate > 0;
                if (voltite && ++voltiteTicks >= Rules.CATALYST_TICKS) {
                    voltiteTicks = 0;
                    items.get(1).shrink(1);
                }
                if (heliox && ++helioxTicks >= Rules.CATALYST_TICKS) {
                    helioxTicks = 0;
                    items.get(2).shrink(1);
                }
                setChanged();
            }
        }
        double removed = running ? cooling : Math.max(cooling, capacity / 40);
        heat = com.itmecasey.arc_energy.Java17.clamp(heat - removed / 20, 0, capacity);
        if (heat >= capacity) {
            if (mode == Config.Overheat.SHUTDOWN) {
                tripped = true;
                status = OVERHEATED;
            } else if (mode == Config.Overheat.MELTDOWN) {
                meltdown();
                return;
            }
        }
        push(ports);
    }

    private void meltdown() {
        float power = (float) Math.min(16, 4 + 2 * Math.cbrt(coils));
        double x = (min.getX() + max.getX() + 1) / 2.0;
        double y = (min.getY() + max.getY() + 1) / 2.0;
        double z = (min.getZ() + max.getZ() + 1) / 2.0;
        heat = 0;
        Level world = level;
        Containers.dropContents(world, worldPosition, this);
        clearContent();
        unform();
        world.removeBlock(worldPosition, false);
        world.explode(null, x, y, z, power, Level.ExplosionInteraction.BLOCK);
    }

    private void capacitor() {
        long capacity = capacity();
        stored = Math.min(stored, capacity);
        List<BusBlockEntity> ports = busEntities();
        long before = stored;
        for (BusBlockEntity bus : ports) {
            BarelyCoreBattery buffer = bus.battery();
            if (bus.output()) {
                int add = (int) Math.min(stored, buffer.capacity() - buffer.amount());
                buffer.set(buffer.amount() + add);
                stored -= add;
            } else {
                int take = (int) Math.min(buffer.amount(), capacity - stored);
                buffer.set(buffer.amount() - take);
                stored += take;
            }
        }
        long delta = stored - before;
        rate = Math.abs(delta);
        running = stored > 0;
        if (delta > 0) {
            if (flow == FLOW_CHARGING || flow == FLOW_IDLE || flowHold <= 0) {
                flow = FLOW_CHARGING;
                flowHold = 20;
            } else {
                flowHold--;
            }
        } else if (delta < 0) {
            if (flow == FLOW_DISCHARGING || flow == FLOW_IDLE || flowHold <= 0) {
                flow = FLOW_DISCHARGING;
                flowHold = 20;
            } else {
                flowHold--;
            }
        } else if (flowHold > 0 && --flowHold == 0) {
            flow = FLOW_IDLE;
        }
        if (stored != before) {
            setChanged();
        }
        push(ports);
    }

    private void substation() {
        long capacity = capacity();
        int capInt = (int) Math.min(Integer.MAX_VALUE, Math.max(1L, capacity));
        if (substationBuffer.capacity() != capInt) {
            int kept = Math.min(substationBuffer.amount(), capInt);
            substationBuffer = new BarelyCoreBattery(capInt, capInt, 0, this::setChanged);
            substationBuffer.set(kept);
        }
        int buffered = substationBuffer.amount();
        if (buffered > 0) {
            long room = Math.max(0L, capacity - stored);
            int drain = (int) Math.min(buffered, room);
            if (drain > 0) {
                stored += drain;
                substationReceived += drain;
                substationBuffer.set(buffered - drain);
            }
        }
        stored = Math.min(stored, capacity);
        int ioRate = Rules.substationRate(coils);
        List<BusBlockEntity> ports = busEntities();
        long moved = 0;
        for (BusBlockEntity bus : ports) {
            bus.setOutput(true);
            bus.setIoRate(ioRate);
            BarelyCoreBattery buffer = bus.battery();
            int add = (int) Math.min(stored, buffer.capacity() - buffer.amount());
            if (add > 0) {
                buffer.set(buffer.amount() + add);
                stored -= add;
                moved += add;
            }
        }
        long pushed = push(ports);
        long received = substationReceived;
        substationReceived = 0;
        rate = Math.max(Math.max(received, moved), pushed);
        boolean activeNow = stored > 0 || received > 0 || moved > 0 || pushed > 0;
        if (activeNow) {
            running = true;
            substationHold = 20;
        } else if (substationHold > 0) {
            substationHold--;
            running = true;
        } else {
            running = false;
        }
        if (moved > 0 || pushed > 0) {
            setChanged();
        }
    }

    private long push(List<BusBlockEntity> ports) {
        long totalSent = 0;
        for (BusBlockEntity bus : ports) {
            if (!bus.output()) {
                continue;
            }
            int budget = Math.min(bus.ioRate(), bus.battery().amount());
            for (Direction side : Direction.values()) {
                if (budget <= 0) {
                    break;
                }
                BlockPos at = bus.getBlockPos().relative(side);
                if (contains(at) || !level.isLoaded(at)) {
                    continue;
                }
                BarelyCoreEnergyStorage target = BarelyCoreTransfers.energy(level, at, side.getOpposite());
                if (target != null) {
                    int sent = target.insert(budget, false);
                    bus.battery().set(bus.battery().amount() - sent);
                    budget -= sent;
                    totalSent += sent;
                }
            }
        }
        return totalSent;
    }

    @Override
    public long energy() {
        if (kind == Kind.CAPACITOR || kind == Kind.SUBSTATION) {
            return stored;
        }
        long total = 0;
        if (level != null && !level.isClientSide) {
            for (BusBlockEntity bus : busEntities()) {
                total += bus.battery().amount();
            }
        }
        return total;
    }

    @Override
    public long capacity() {
        if (min == null) {
            return 0;
        }
        return switch (kind) {
            case CAPACITOR -> Rules.capacity(coils, max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1);
            case SUBSTATION -> Rules.substationBuffer(coils);
            default -> (long) buses.size() * Rules.BUS_BUFFER;
        };
    }

    @Override
    public long rate() {
        return rate;
    }

    @Override
    public int stat(int index) {
        return switch (index) {
            case 0 -> min == null ? 0 : (int) (100 * heat / Rules.heatCapacity(casings));
            case 1 -> (int) (1000 * Math.max(0, fuel) / Rules.ROD_UNITS);
            case 2 -> min == null && scan != null ? CHECKING : status;
            case 3 -> min == null ? 0 : max.getX() - min.getX() + 1;
            case 4 -> min == null ? 0 : max.getY() - min.getY() + 1;
            case 5 -> min == null ? 0 : max.getZ() - min.getZ() + 1;
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag out) {
        super.saveAdditional(out);
        out.putLong("stored", stored);
        out.putDouble("fuel", fuel);
        out.putDouble("heat", heat);
        out.putInt("voltite_ticks", voltiteTicks);
        out.putInt("heliox_ticks", helioxTicks);
        out.putBoolean("tripped", tripped);
        out.putBoolean("running", running);
        out.putByte("flow", (byte) flow);
        out.putBoolean("guide_on", guideEnabled);
        out.putBoolean("guide_full", guideFull);
        out.putInt("guide_w", guideW);
        out.putInt("guide_h", guideH);
        out.putInt("guide_d", guideD);
        out.putInt("guide_yoff", guideYOffset);
        if (lastMin != null && lastMax != null && lastKinds.length > 0) {
            out.putLong("last_min", lastMin.asLong());
            out.putLong("last_max", lastMax.asLong());
            out.putIntArray("last_kinds", encode(lastKinds));
        }
        if (min != null) {
            out.putLong("min", min.asLong());
            out.putLong("max", max.asLong());
            out.putInt("casings", casings);
            out.putInt("coils", coils);
            out.putInt("frames", frames);
            out.putIntArray("windows", windows);
            out.putIntArray("kinds", encode(kinds));
            int[] flat = new int[buses.size() * 3];
            for (int i = 0; i < buses.size(); i++) {
                flat[i * 3] = buses.get(i).getX();
                flat[i * 3 + 1] = buses.get(i).getY();
                flat[i * 3 + 2] = buses.get(i).getZ();
            }
            out.putIntArray("buses", flat);
        }
    }

    @Override
    public void load(CompoundTag input) {
        super.load(input);
        stored = input.getLong("stored");
        fuel = input.getDouble("fuel");
        heat = input.getDouble("heat");
        voltiteTicks = input.getInt("voltite_ticks");
        helioxTicks = input.getInt("heliox_ticks");
        tripped = input.getBoolean("tripped");
        running = input.getBoolean("running");
        flow = input.getByte("flow");
        guideEnabled = !input.contains("guide_on") || input.getBoolean("guide_on");
        guideFull = input.getBoolean("guide_full");
        int defSize = kind == Kind.SUBSTATION ? Rules.SUBSTATION_MIN : 5;
        guideW = input.contains("guide_w") ? input.getInt("guide_w") : defSize;
        guideH = input.contains("guide_h") ? input.getInt("guide_h") : defSize;
        guideD = input.contains("guide_d") ? input.getInt("guide_d") : defSize;
        guideYOffset = input.getInt("guide_yoff");
        if (input.contains("last_min")) {
            BlockPos sm = BlockPos.of(input.getLong("last_min"));
            BlockPos sx = BlockPos.of(input.getLong("last_max"));
            int size = (sx.getX() - sm.getX() + 1) * (sx.getY() - sm.getY() + 1) * (sx.getZ() - sm.getZ() + 1);
            lastMin = sm;
            lastMax = sx;
            lastKinds = size > 0 ? decode(input.getIntArray("last_kinds"), size) : new byte[0];
        } else {
            lastMin = lastMax = null;
            lastKinds = new byte[0];
        }
        guideVersion++;
        if (input.contains("min")) {
            BlockPos nextMin = BlockPos.of(input.getLong("min"));
            BlockPos nextMax = BlockPos.of(input.getLong("max"));
            int[] rawWindows = input.getIntArray("windows");
            int[] nextWindows = rawWindows.length > 0 ? rawWindows : noWindows();
            byte[] nextKinds = decode(input.getIntArray("kinds"),
                    (nextMax.getX() - nextMin.getX() + 1) * (nextMax.getY() - nextMin.getY() + 1) * (nextMax.getZ() - nextMin.getZ() + 1));
            boolean structChanged = !nextMin.equals(min) || !nextMax.equals(max)
                    || !java.util.Arrays.equals(nextWindows, windows) || !java.util.Arrays.equals(nextKinds, kinds);
            min = nextMin;
            max = nextMax;
            casings = input.getInt("casings");
            coils = input.getInt("coils");
            frames = input.getInt("frames");
            if (structChanged) {
                windows = nextWindows;
                kinds = nextKinds;
                structureVersion++;
            }
            int[] flat = input.getIntArray("buses");
            List<BlockPos> list = new ArrayList<>(flat.length / 3);
            for (int i = 0; i + 2 < flat.length; i += 3) {
                list.add(new BlockPos(flat[i], flat[i + 1], flat[i + 2]));
            }
            buses = list;
            status = OK;
        } else {
            if (min != null) {
                structureVersion++;
            }
            min = max = null;
            buses = List.of();
            windows = noWindows();
            kinds = new byte[0];
        }
    }

    /** Runs of the same kind, as (run << 8 | kind): a big mostly empty box stays small on the wire. */
    static int[] encode(byte[] kinds) {
        java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
        int i = 0;
        while (i < kinds.length) {
            int j = i;
            while (j < kinds.length && kinds[j] == kinds[i] && j - i < 0x7FFFFF) {
                j++;
            }
            out.add((j - i) << 8 | kinds[i]);
            i = j;
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    static byte[] decode(int[] runs, int size) {
        byte[] out = new byte[size];
        int at = 0;
        for (int run : runs) {
            int length = run >>> 8;
            for (int k = 0; k < length && at < size; k++) {
                out[at++] = (byte) (run & 0xFF);
            }
        }
        return out;
    }

    /** One validation pass: flood over the shell blocks to find the box, then check every position in it, a budget at a time. */
    private final class Scan {
        enum Result { WORKING, DONE, UNLOADED }

        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        final Set<BlockPos> seen = new HashSet<>();
        final List<BlockPos> parts = new ArrayList<>();
        final List<BlockPos> buses = new ArrayList<>();
        int[] windows = noWindows();
        BlockPos min = worldPosition;
        BlockPos max = worldPosition;
        int error = OK;
        int casings;
        int coils;
        int frames;
        int controllers;
        byte[] kinds = new byte[0];
        long index = -1;

        Scan() {
            queue.add(worldPosition);
            seen.add(worldPosition);
        }

        Result step(int budget) {
            int[] limit = limits();
            while (index < 0 && budget-- > 0) {
                BlockPos pos = queue.poll();
                if (pos == null) {
                    int w = max.getX() - min.getX() + 1;
                    int h = max.getY() - min.getY() + 1;
                    int d = max.getZ() - min.getZ() + 1;
                    int least = Config.minSize.get();
                    if (kind == Kind.SUBSTATION) {
                        if (w < Rules.SUBSTATION_MIN || h < Rules.SUBSTATION_MIN || d < Rules.SUBSTATION_MIN
                                || w > Rules.SUBSTATION_MAX || h > Rules.SUBSTATION_MAX || d > Rules.SUBSTATION_MAX) {
                            error = BAD_SIZE;
                            return Result.DONE;
                        }
                    } else if (w < least || h < least || d < least || (w & 1) == 0 || (d & 1) == 0) {
                        error = BAD_SIZE;
                        return Result.DONE;
                    }
                    index = 0;
                    break;
                }
                for (Direction side : Direction.values()) {
                    BlockPos next = pos.relative(side);
                    if (seen.contains(next)) {
                        continue;
                    }
                    if (!level.isLoaded(next)) {
                        return Result.UNLOADED;
                    }
                    if (level.getBlockState(next).getBlock() instanceof PartBlock part && part.part.shell) {
                        seen.add(next);
                        queue.add(next);
                        min = new BlockPos(Math.min(min.getX(), next.getX()), Math.min(min.getY(), next.getY()), Math.min(min.getZ(), next.getZ()));
                        max = new BlockPos(Math.max(max.getX(), next.getX()), Math.max(max.getY(), next.getY()), Math.max(max.getZ(), next.getZ()));
                        if (max.getX() - min.getX() >= limit[0] || max.getY() - min.getY() >= limit[1] || max.getZ() - min.getZ() >= limit[2]) {
                            error = BAD_SIZE;
                            return Result.DONE;
                        }
                    }
                }
            }
            if (index < 0) {
                return Result.WORKING;
            }
            int w = max.getX() - min.getX() + 1;
            int h = max.getY() - min.getY() + 1;
            int d = max.getZ() - min.getZ() + 1;
            long total = (long) w * h * d;
            if (kinds.length != total) {
                kinds = new byte[(int) total];
            }
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            while (index < total && budget-- > 0) {
                int x = (int) (index % w);
                int z = (int) (index / w % d);
                int y = (int) (index / w / d);
                index++;
                at.set(min.getX() + x, min.getY() + y, min.getZ() + z);
                if (!level.isLoaded(at)) {
                    return Result.UNLOADED;
                }
                BlockState state = level.getBlockState(at);
                Part part = state.getBlock() instanceof PartBlock block ? block.part : null;
                boolean shell = x == 0 || y == 0 || z == 0 || x == w - 1 || y == h - 1 || z == d - 1;
                if (shell) {
                    if (part == null || !part.shell) {
                        error = BAD_SHELL;
                        return Result.DONE;
                    }
                } else if (part == null ? !state.isAir() : !part.interior) {
                    error = BAD_INTERIOR;
                    return Result.DONE;
                }
                if (part == null) {
                    continue;
                }
                kinds[(int) (index - 1)] = (byte) switch (part) {
                    case CASING -> 1;
                    case GLASS -> 2;
                    case COIL -> 3;
                    case FRAME -> 4;
                    case BUS -> 5;
                    case REACTOR, CAPACITOR, SUBSTATION -> 6;
                };
                BlockPos pos = at.immutable();
                parts.add(pos);
                switch (part) {
                    case CASING -> casings++;
                    case COIL -> coils++;
                    case FRAME -> frames++;
                    case BUS -> buses.add(pos);
                    case REACTOR, CAPACITOR, SUBSTATION -> {
                        if (!part.id.equals(kind.block)) {
                            error = CONTROLLERS;
                            return Result.DONE;
                        }
                        controllers++;
                    }
                    case GLASS -> window(x, y, z, w, h, d);
                }
            }
            if (index < total) {
                return Result.WORKING;
            }
            if (kind == Kind.SUBSTATION) {
                error = controllers != 1 ? CONTROLLERS : buses.isEmpty() ? NO_BUS : OK;
            } else {
                error = controllers != 1 ? CONTROLLERS : coils == 0 ? NO_COIL : buses.isEmpty() ? NO_BUS : OK;
            }
            return Result.DONE;
        }

        private int[] limits() {
            if (kind == Kind.SUBSTATION) {
                return new int[] {Rules.SUBSTATION_MAX, Rules.SUBSTATION_MAX, Rules.SUBSTATION_MAX};
            }
            int size = Config.maxSize.get();
            int w = Config.maxWidth.get();
            int h = Config.maxHeight.get();
            int d = Config.maxDepth.get();
            return new int[] {w < 0 ? size : w, h < 0 ? size : h, d < 0 ? size : d};
        }

        /** Grows the window of each face this glass block lies in. */
        private void window(int x, int y, int z, int w, int h, int d) {
            if (x == 0) grow(Direction.WEST, z, y);
            if (x == w - 1) grow(Direction.EAST, z, y);
            if (z == 0) grow(Direction.NORTH, x, y);
            if (z == d - 1) grow(Direction.SOUTH, x, y);
            if (y == 0) grow(Direction.DOWN, x, z);
            if (y == h - 1) grow(Direction.UP, x, z);
        }

        private void grow(Direction face, int u, int v) {
            int i = face.ordinal() * 4;
            if (windows[i] < 0) {
                windows[i] = u;
                windows[i + 1] = v;
                windows[i + 2] = u + 1;
                windows[i + 3] = v + 1;
            } else {
                windows[i] = Math.min(windows[i], u);
                windows[i + 1] = Math.min(windows[i + 1], v);
                windows[i + 2] = Math.max(windows[i + 2], u + 1);
                windows[i + 3] = Math.max(windows[i + 3], v + 1);
            }
        }
    }
}
