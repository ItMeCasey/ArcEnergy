package com.itmecasey.arc_energy.pylon;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.script.ScriptEvents;
import com.itmecasey.barelycore.api.compat.BarelyCoreEnergyStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The base of a pylon: its chips, its buffer, its links and the sending. */
public class PylonBlockEntity extends ArcBlockEntity {
    public static final int MAX_MASTS = 14;
    /** High bit set on the partner pylon so its crown glows while power flows across an incoming link. */
    private static final int REMOTE_ACTIVE = 1 << 30;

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
        int rate = Rules.pylonRate(speedTier);
        return new BarelyCoreBattery(Rules.pylonBuffer(capacityTier), rate, rate, this::setChanged);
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

    public void markLinkedActive() {
        seen |= REMOTE_ACTIVE;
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
            active = seen = 0;
            sync();
            return 1;
        }
        PylonBlockEntity otherPylon = level != null && level.getBlockEntity(target) instanceof PylonBlockEntity p ? p : null;
        if (otherPylon != null && otherPylon.links.remove(worldPosition)) {
            otherPylon.active = otherPylon.seen = 0;
            otherPylon.sync();
            return 1;
        }
        int allowedRange = otherPylon != null ? Math.max(range(), otherPylon.range()) : range();
        BlockPos fromPos = masts > 0 ? crown() : worldPosition;
        BlockPos toPos;
        if (otherPylon != null && otherPylon.masts() > 0) {
            toPos = otherPylon.crown();
        } else if (level != null && level.getBlockEntity(target) instanceof ControllerBlockEntity sub
                && sub.kind == Kind.SUBSTATION && sub.formed()) {
            toPos = sub.receiverBlock();
        } else {
            toPos = target;
        }
        if (Math.sqrt(toPos.distSqr(fromPos)) > allowedRange) {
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

    static int countMasts(BlockGetter blocks, BlockPos base) {
        int count = 0;
        Block mast = ModContent.blocks().get("pylon_mast");
        while (count <= MAX_MASTS && blocks.getBlockState(base.above(count + 1)).is(mast)) {
            count++;
        }
        return count;
    }

    static int findMasts(BlockGetter blocks, BlockPos base) {
        int count = countMasts(blocks, base);
        Block crown = ModContent.blocks().get("pylon_crown");
        return count >= 1 && count <= MAX_MASTS && blocks.getBlockState(base.above(count + 1)).is(crown) ? count : 0;
    }

    /** Looks for masts and a crown above the base, and switches the parts between loose and formed. */
    public void check() {
        int count = countMasts(level, worldPosition);
        int found = findMasts(level, worldPosition);
        int top = Math.max(masts, count) + 1;
        for (int i = 0; i <= top; i++) {
            BlockPos pos = worldPosition.above(i);
            BlockState state = level.getBlockState(pos);
            if (i > 0 && state.getBlock() instanceof PylonBaseBlock) {
                break;
            }
            if (!(state.getBlock() instanceof PylonBlock)) {
                continue;
            }
            boolean formed = found > 0 && i <= found + 1;
            if (state.getValue(PylonBlock.FORMED) != formed) {
                level.setBlock(pos, state.setValue(PylonBlock.FORMED, formed), Block.UPDATE_CLIENTS);
            }
        }
        boolean changed = found != masts;
        masts = found;
        if (found == 0 && !links.isEmpty()) {
            // An incomplete tower is no longer a valid linked endpoint.
            links.clear();
            active = seen = 0;
            changed = true;
        }
        if (changed) {
            sync();
        }
    }

    /** Never discard links simply because their target chunk isn't currently loaded. */
    private void pruneBrokenLinks() {
        boolean changed = links.removeIf(target -> {
            if (!level.isLoaded(target)) {
                return false;
            }
            if (level.getBlockEntity(target) instanceof PylonBlockEntity) {
                return findMasts(level, target) == 0;
            }
            // Old saves have position-only links, so absence is the safe criterion
            // for a destroyed ordinary FE block as well as a destroyed pylon base.
            return level.getBlockState(target).isAir();
        });
        if (changed) {
            // Link indexes are used as effect bits; don't carry bits over to new indexes.
            active = seen = 0;
            sync();
        }
    }

    @Override
    public void serverTick() {
        if (ticks++ % 10 == 0) {
            check();
            pruneBrokenLinks();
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
        for (int i = 0; i < usable; i++) {
            BlockPos target = links.get(i);
            if (!level.isLoaded(target)) {
                continue;
            }
            if (level.getBlockEntity(target) instanceof PylonBlockEntity other) {
                if (other.masts() == 0) {
                    continue;
                }
                double distance = Math.sqrt(other.crown().distSqr(crown()));
                int effRange = Math.max(range, other.range());
                if (distance > effRange) {
                    continue;
                }
                BarelyCoreBattery otherStore = other.battery();
                long aAmt = store.amount();
                long aCap = store.capacity();
                long bAmt = otherStore.amount();
                long bCap = otherStore.capacity();
                if (aCap <= 0 || bCap <= 0) {
                    continue;
                }
                double eq = (double) (aAmt + bAmt) / (aCap + bCap);
                long targetA = Math.round(eq * aCap);
                long diff = aAmt - targetA;
                if (diff > 0 && budget > 0) {
                    int share = budget / (usable - i);
                    int maxSend = (int) Math.min(diff, share);
                    double arrives = Rules.pylonArrives(distance, effRange, tier("efficiency"));
                    int accepted = otherStore.insert((int) (maxSend * arrives), false);
                    if (accepted > 0) {
                        int paid = (int) Math.min(maxSend, Math.ceil(accepted / arrives));
                        store.set(store.amount() - paid);
                        budget -= paid;
                        sent += accepted;
                        seen |= 1 << i;
                        other.markLinkedActive();
                    }
                } else if (diff < 0) {
                    int otherRate = Rules.pylonRate(other.tier("speed"));
                    int room = store.capacity() - store.amount();
                    int maxSend = (int) Math.min(-diff, Math.min(otherRate, otherStore.amount()));
                    if (maxSend > 0 && room > 0) {
                        double arrives = Rules.pylonArrives(distance, effRange, other.tier("efficiency"));
                        int accepted = store.insert((int) (maxSend * arrives), false);
                        if (accepted > 0) {
                            int paid = (int) Math.min(maxSend, Math.ceil(accepted / arrives));
                            otherStore.set(otherStore.amount() - paid);
                            other.sent += accepted;
                            other.setChanged();
                            sent += accepted;
                            seen |= 1 << i;
                            other.markLinkedActive();
                        }
                    }
                }
                continue;
            }
            BlockPos endpoint = target;
            BarelyCoreEnergyStorage sink;
            if (level.getBlockEntity(target) instanceof ControllerBlockEntity sub && sub.kind == Kind.SUBSTATION) {
                if (!sub.formed()) {
                    continue;
                }
                endpoint = sub.receiverBlock();
                sink = sub.substationInput();
            } else {
                sink = sink(target);
            }
            double distance = Math.sqrt(endpoint.distSqr(crown()));
            if (distance > range) {
                continue;
            }
            if (sink == null) {
                continue;
            }
            double arrives = Rules.pylonArrives(distance, range, tier("efficiency"));
            int accepted = 0;
            if (budget > 0) {
                int share = budget / (usable - i);
                accepted = sink.insert((int) (share * arrives), false);
                if (accepted > 0) {
                    int paid = (int) Math.min(budget, Math.ceil(accepted / arrives));
                    store.set(store.amount() - paid);
                    budget -= paid;
                    sent += accepted;
                    seen |= 1 << i;
                }
            }
            if (accepted == 0) {
                int room = store.capacity() - store.amount();
                int pullCap = Math.min(Rules.pylonRate(tier("speed")), room);
                if (pullCap > 0 && sink.amount() > 0) {
                    boolean outputOnly = sink.insert(1, true) == 0;
                    int want = 0;
                    if (outputOnly) {
                        want = pullCap;
                    } else if (sink.capacity() > 0 && (long) store.amount() * sink.capacity() < (long) sink.amount() * store.capacity()) {
                        double eq = (double) ((long) store.amount() + sink.amount()) / ((long) store.capacity() + sink.capacity());
                        long diff = Math.round(eq * store.capacity()) - store.amount();
                        want = (int) Math.min(pullCap, Math.max(0L, diff));
                    }
                    if (want > 0) {
                        int rawWant = (int) Math.min(Rules.pylonRate(tier("speed")), Math.ceil(want / arrives));
                        int simPull = sink.extract(rawWant, true);
                        int canAccept = store.insert((int) (simPull * arrives), true);
                        if (canAccept > 0) {
                            int toPull = (int) Math.min(simPull, Math.ceil(canAccept / arrives));
                            int pulled = sink.extract(toPull, false);
                            int gained = store.insert((int) (pulled * arrives), false);
                            if (gained > 0) {
                                sent += gained;
                                seen |= 1 << i;
                            }
                        }
                    }
                }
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
