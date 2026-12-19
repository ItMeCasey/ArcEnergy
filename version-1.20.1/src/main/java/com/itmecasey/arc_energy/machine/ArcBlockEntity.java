package com.itmecasey.arc_energy.machine;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.menu.ArcMenu;
import com.itmecasey.arcdriller.item.UpgradeChipItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** What every Arc Energy block with a screen shares: its slots, its Arc Driller chips and the numbers the screen shows. */
public abstract class ArcBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    /** energy, capacity and rate are longs of four shorts each, then heat, progress, status, width, height, depth, links. */
    public static final int DATA = 19;

    public final Kind kind;
    protected NonNullList<ItemStack> items;
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            if (index < 12) {
                long value = index < 4 ? energy() : index < 8 ? capacity() : rate();
                return (int) (value >>> (16 * (index & 3))) & 0xFFFF;
            }
            return stat(index - 12) & 0xFFFF;
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA;
        }
    };

    protected ArcBlockEntity(BlockEntityType<?> type, Kind kind, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.kind = kind;
        items = NonNullList.withSize(kind.slots(), ItemStack.EMPTY);
    }

    public abstract long energy();

    public abstract long capacity();

    /** FE a tick the block is making, using or sending. */
    public abstract long rate();

    /** 0 heat %, 1 progress (0-1000), 2 status, 3 width, 4 height, 5 depth, 6 links. */
    public int stat(int index) {
        return 0;
    }

    public void serverTick() {
    }

    /** The tier of the chip fitted for an augment: how many of it are in its slot. */
    public int tier(String augment) {
        for (int i = 0; i < kind.chips.length; i++) {
            if (kind.chips[i].equals(augment)) {
                return Math.min(5, items.get(kind.plain + i).getCount());
            }
        }
        return 0;
    }

    public static boolean isChip(Kind kind, int slot, ItemStack stack) {
        return slot >= kind.plain && slot < kind.slots()
                && stack.getItem() instanceof UpgradeChipItem chip && chip.augment().equals(kind.chips[slot - kind.plain]);
    }

    /** Whether a player may put this stack in that slot. */
    public static boolean fits(Kind kind, int slot, ItemStack stack) {
        return slot < kind.plain ? MachineSlots.accepts(kind, slot, stack) : isChip(kind, slot, stack);
    }

    public void sync() {
        if (level != null && !level.isClientSide) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new ArcMenu(kind, id, inventory, this, data);
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(net.minecraft.world.entity.player.Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public int getContainerSize() {
        return kind.slots();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        int[] slots = new int[kind.plain];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i;
        }
        return slots;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < kind.plain && MachineSlots.accepts(kind, slot, stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return MachineSlots.isOutput(kind, slot);
    }

    @Override
    protected void saveAdditional(CompoundTag out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, items);
    }

    @Override
    public void load(CompoundTag input) {
        super.load(input);
        items = NonNullList.withSize(kind.slots(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
    }
}
