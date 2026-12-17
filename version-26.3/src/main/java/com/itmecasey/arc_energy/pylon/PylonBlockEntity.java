package com.itmecasey.arc_energy.pylon;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.script.ScriptEvents;
import com.itmecasey.barelycore.api.compat.BarelyCoreEnergyStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The base of a pylon: its chips, its buffer, its links and the sending. */
public class PylonBlockEntity extends ArcBlockEntity {
    public static final int MAX_MASTS = 14;

    private BarelyCoreBattery battery = make(0, 0);
    private final List<BlockPos> links = new ArrayList<>();
    /** Masts between base and crown; 0 while the pylon is not complete. */
    private int masts;
    /** Bit per link: FE went down it lately. */
    private int active;
    private int ticks;
    private long sent;
    private int seen;
    private int rateTier;

    public PylonBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.pylonType(), Kind.PYLON, pos, state);
    }

    private BarelyCoreBattery make(int capacityTier, int speedTier) {
        return new BarelyCoreBattery(Rules.pylonBuffer(capacityTier), Rules.pylonRate(speedTier), 0, this::setChanged);
    }

    public BarelyCoreBattery battery() {
        int capacity = Rules.pylonBuffer(tier("capacity"));
        if (battery.capacity() != capacity || rateTier != tier("speed")) {
            rateTier = tier("speed");
            int kept = Math.min(battery.amount(), capacity);
            battery = make(tier("capacity"), rateTier);
            battery.set(kept);
        }
        return battery;
    }

    public List<BlockPos> links() {
        return links;
    }

    /** Forge asks the block entity for this: the tower and its crown are drawn from the base. */
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(1).expandTowards(0, masts + 3, 0);
    }

    public int masts() {
        return masts;
    }

    public int active() {
        return active;
    }

    public BlockPos crown() {
        return worldPosition.above(masts + 1);
    }

    public int range() {
        return Rules.pylonRange(tier("range"));
    }

    /** 0 linked, 1 unlinked, 2 too far, 3 no free link, 4 itself. */
    public int toggle(BlockPos target) {
        if (target.equals(worldPosition)) {
            return 4;
        }
        if (links.remove(target)) {
            sync();
            return 1;
        }
        if (Math.sqrt(target.distSqr(masts > 0 ? crown() : worldPosition)) > range()) {
            return 2;
        }
        if (links.size() >= Rules.pylonLinks(tier("parallel"))) {
            return 3;
        }
        links.add(target.immutable());
        sync();
        ScriptEvents.fire("link", worldPosition, "pylon", links.size());
        return 0;
    }

    /** Looks for masts and a crown above the base, and switches the parts between loose and formed. */
    public void check() {
        int count = 0;
        Block mast = ModContent.blocks().get("pylon_mast");
        Block crown = ModContent.blocks().get("pylon_crown");
        while (count <= MAX_MASTS && level.getBlockState(worldPosition.above(count + 1)).is(mast)) {
            count++;
        }
        int found = count >= 1 && count <= MAX_MASTS && level.getBlockState(worldPosition.above(count + 1)).is(crown) ? count : 0;
        int top = Math.max(masts, count) + 1;
        for (int i = 0; i <= top; i++) {
            BlockPos pos = worldPosition.above(i);
            BlockState state = level.getBlockState(pos);
            if (!state.hasProperty(PylonBlock.FORMED)) {
                continue;
            }
            boolean formed = found > 0 && i <= found + 1;
            if (state.getValue(PylonBlock.FORMED) != formed) {
                level.setBlock(pos, state.setValue(PylonBlock.FORMED, formed), Block.UPDATE_CLIENTS);
            }
        }
        if (found != masts) {
            masts = found;
            sync();
        }
    }

    @Override
    public void serverTick() {
        if (ticks++ % 10 == 0) {
            check();
            if (seen != active) {
                active = seen;
                sync();
            }
            seen = 0;
        }
        sent = 0;
        if (masts == 0 || links.isEmpty()) {
            return;
        }
        BarelyCoreBattery store = battery();
        int budget = Math.min(store.amount(), Rules.pylonRate(tier("speed")));
        int range = range();
        int usable = Math.min(links.size(), Rules.pylonLinks(tier("parallel")));
        for (int i = 0; i < usable && budget > 0; i++) {
            BlockPos target = links.get(i);
            double distance = Math.sqrt(target.distSqr(crown()));
            if (distance > range || !level.isLoaded(target)) {
                continue;
            }
            BarelyCoreEnergyStorage sink = sink(target);
            if (sink == null) {
                continue;
            }
            double arrives = Rules.pylonArrives(distance, range, tier("efficiency"));
            int share = budget / (usable - i);
            int accepted = sink.insert((int) (share * arrives), false);
            if (accepted > 0) {
                int paid = (int) Math.min(budget, Math.ceil(accepted / arrives));
                store.set(store.amount() - paid);
                budget -= paid;
                sent += accepted;
                seen |= 1 << i;
            }
        }
        if (sent > 0) {
            setChanged();
        }
    }

    private BarelyCoreEnergyStorage sink(BlockPos target) {
        BarelyCoreEnergyStorage storage = BarelyCoreTransfers.energy(level, target, null);
        for (Direction side : Direction.values()) {
            if (storage != null) {
                break;
            }
            storage = BarelyCoreTransfers.energy(level, target, side);
        }
        return storage;
    }

    @Override
    public long energy() {
        return battery().amount();
    }

    @Override
    public long capacity() {
        return battery().capacity();
    }

    @Override
    public long rate() {
        return sent;
    }

    @Override
    public int stat(int index) {
        return switch (index) {
            case 1 -> range();
            case 2 -> masts > 0 ? 0 : 9;
            case 3 -> Rules.pylonLinks(tier("parallel"));
            case 6 -> links.size();
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        battery().save(out, "energy");
        out.putInt("masts", masts);
        out.putInt("active", active);
        int[] flat = new int[links.size() * 3];
        for (int i = 0; i < links.size(); i++) {
            flat[i * 3] = links.get(i).getX();
            flat[i * 3 + 1] = links.get(i).getY();
            flat[i * 3 + 2] = links.get(i).getZ();
        }
        out.putIntArray("links", flat);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        rateTier = tier("speed");
        battery = make(tier("capacity"), rateTier);
        battery.load(input, "energy");
        masts = input.getIntOr("masts", 0);
        active = input.getIntOr("active", 0);
        links.clear();
        int[] flat = input.getIntArray("links").orElse(new int[0]);
        for (int i = 0; i + 2 < flat.length; i += 3) {
            links.add(new BlockPos(flat[i], flat[i + 1], flat[i + 2]));
        }
    }
}
