package com.itmecasey.arc_energy.menu;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import com.itmecasey.arc_energy.machine.InfuserBlockEntity;
import com.itmecasey.barelycore.api.inventory.MenuTransfers;
import com.itmecasey.barelycore.api.inventory.PlayerInventorySlots;
import com.itmecasey.barelycore.api.inventory.SlotRange;
import com.itmecasey.barelycore.api.layout.UpgradeStripLayout;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** One menu for every Arc Energy screen; the kind says which slots it has. */
public class ArcMenu extends AbstractContainerMenu {
    public static final int WIDTH = 212;
    public static final int INV_X = 25;
    public static final int LIFT = UpgradeStripLayout.Y;

    public static int height(Kind kind) {
        return switch (kind) {
            case REACTOR -> 218;
            case INFUSER -> 198;
            case PULVERIZER, REFINER -> 192;
            default -> 186;
        };
    }

    public static int invY(Kind kind) {
        return switch (kind) {
            case REACTOR -> 132;
            case INFUSER -> 112;
            case PULVERIZER, REFINER -> 106;
            default -> 100;
        };
    }

    /** The chip slots, in a window a few pixels clear of the panel's right edge. */
    public static UpgradeStripLayout strip(Kind kind) {
        return new UpgradeStripLayout(WIDTH + 4, kind.chips.length);
    }

    public final Kind kind;
    private final Container container;
    private final ContainerData data;

    public ArcMenu(Kind kind, int id, Inventory inventory) {
        this(kind, id, inventory, new SimpleContainer(kind.slots()), new SimpleContainerData(ArcBlockEntity.DATA));
    }

    public ArcMenu(Kind kind, int id, Inventory inventory, Container container, ContainerData data) {
        super(Menus.ALL.get(kind).type(), id);
        this.kind = kind;
        this.container = container;
        this.data = data;
        int[][] plain = switch (kind) {
            case PULVERIZER -> new int[][] {{62, 64}, {140, 64}};
            case REFINER -> new int[][] {{48, 64}, {70, 64}, {146, 64}};
            case INFUSER -> new int[][] {{42, 62}, {92, 62}, {160, 62}};
            case REACTOR -> new int[][] {{40, 86}, {76, 86}, {98, 86}, {168, 86}};
            default -> new int[0][];
        };
        for (int i = 0; i < kind.slots(); i++) {
            int index = i;
            int x = i < kind.plain ? plain[i][0] : strip(kind).slot(i - kind.plain).x() + 1;
            int y = i < kind.plain ? plain[i][1] : strip(kind).slot(i - kind.plain).y() + 1 - LIFT;
            addSlot(new Slot(container, i, x, y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return ArcBlockEntity.fits(kind, index, stack);
                }

                @Override
                public int getMaxStackSize() {
                    return index < kind.plain ? super.getMaxStackSize() : 5;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, INV_X + col * 18, invY(kind) + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, INV_X + col * 18, invY(kind) + 58));
        }
        addDataSlots(data);
    }

    private long number(int first) {
        long value = 0;
        for (int i = 3; i >= 0; i--) {
            value = value << 16 | (data.get(first + i) & 0xFFFF);
        }
        return value;
    }

    public long energy() {
        return number(0);
    }

    public long capacity() {
        return number(4);
    }

    public long rate() {
        return number(8);
    }

    public int stat(int index) {
        return data.get(12 + index) & 0xFFFF;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int own = kind.slots();
        boolean moved = MenuTransfers.moveBetweenMachineAndPlayer(this::moveItemStackTo, stack, new SlotRange(0, own),
                new PlayerInventorySlots(new SlotRange(own, own + 27), new SlotRange(own + 27, own + 36)), index);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0 && container instanceof InfuserBlockEntity infuser) {
            infuser.dumpInfusion();
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }
}
