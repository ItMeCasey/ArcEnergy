package com.itmecasey.arc_energy.machine;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.arc_energy.recipe.InfusingInput;
import com.itmecasey.arc_energy.recipe.InfusingRecipe;
import com.itmecasey.arc_energy.script.ScriptEvents;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The Arc Infuser: loads dusts/crystals/slag into an internal infusion buffer and blends them into alloy ingots. */
public class InfuserBlockEntity extends ArcBlockEntity {
    private static final int INPUT_RATE = 100_000;

    private BarelyCoreBattery battery;
    private Infusion infusion = Infusion.NONE;
    private int infuseAmount;
    private int progress;
    private int needed;
    private int using;

    public InfuserBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.infuserType(), Kind.INFUSER, pos, state);
        battery = new BarelyCoreBattery(Rules.machineBuffer(0), INPUT_RATE, 0, this::setChanged);
    }

    public BarelyCoreBattery battery() {
        int capacity = Rules.machineBuffer(tier("capacity"));
        if (battery.capacity() != capacity) {
            int kept = Math.min(battery.amount(), capacity);
            battery = new BarelyCoreBattery(capacity, INPUT_RATE, 0, this::setChanged);
            battery.set(kept);
        }
        return battery;
    }

    public Infusion infusion() {
        return infusion;
    }

    public int infuseAmount() {
        return infuseAmount;
    }

    public void dumpInfusion() {
        if (infusion != Infusion.NONE || infuseAmount != 0 || progress != 0) {
            infusion = Infusion.NONE;
            infuseAmount = 0;
            progress = 0;
            setChanged();
        }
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
        return using;
    }

    @Override
    public int stat(int index) {
        return switch (index) {
            case 1 -> needed > 0 ? progress * 1000 / needed : 0;
            case 2 -> infusion.ordinal();
            case 3 -> infuseAmount;
            default -> 0;
        };
    }

    @Override
    public void serverTick() {
        using = 0;
        // 1. Absorb infusion items from slot 0 into internal buffer.
        ItemStack fuelStack = items.get(0);
        if (!fuelStack.isEmpty()) {
            Infusion incoming = MachineSlots.infusionOf(fuelStack);
            if (incoming != Infusion.NONE
                    && (infuseAmount == 0 || infusion == incoming)
                    && infuseAmount + incoming.yieldMb <= Infusion.CAPACITY) {
                fuelStack.shrink(1);
                infusion = incoming;
                infuseAmount += incoming.yieldMb;
                setChanged();
            }
        }

        // 2. Match recipe against base slot 1 + internal buffer.
        ServerLevel server = (ServerLevel) level;
        ItemStack baseStack = items.get(1);
        if (baseStack.isEmpty() || infusion == Infusion.NONE || infuseAmount <= 0) {
            progress = 0;
            syncLit(false);
            return;
        }
        InfusingInput input = new InfusingInput(baseStack, infusion, infuseAmount);
        InfusingRecipe recipe = server.getRecipeManager()
                .getRecipeFor(ModContent.INFUSING, input, server)
                .map(RecipeHolder::value).orElse(null);
        if (recipe == null) {
            progress = 0;
            syncLit(false);
            return;
        }
        ItemStack result = recipe.assemble(input, server.registryAccess());
        ItemStack outSlot = items.get(2);
        if (!outSlot.isEmpty() && (!ItemStack.isSameItemSameComponents(outSlot, result)
                || outSlot.getCount() + result.getCount() > outSlot.getMaxStackSize())) {
            syncLit(false);
            return;
        }
        needed = Rules.machineTicks(recipe.time(), tier("speed"));
        int cost = Math.max(1, Rules.machineEnergy(recipe.energy(), tier("efficiency")) / needed);
        BarelyCoreBattery store = battery();
        if (store.amount() < cost) {
            syncLit(false);
            return;
        }
        store.set(store.amount() - cost);
        using = cost;
        syncLit(true);
        setChanged();
        if (++progress < needed) {
            return;
        }
        progress = 0;
        baseStack.shrink(1);
        infuseAmount -= recipe.amount();
        if (infuseAmount <= 0) {
            infuseAmount = 0;
            infusion = Infusion.NONE;
        }
        if (outSlot.isEmpty()) {
            items.set(2, result);
        } else {
            outSlot.grow(result.getCount());
        }
        ScriptEvents.fire("process", worldPosition, BuiltInRegistries.ITEM.getKey(result.getItem()).toString(), result.getCount());
    }

    private void syncLit(boolean active) {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (state.hasProperty(ArcBlock.LIT) && state.getValue(ArcBlock.LIT) != active) {
            level.setBlock(worldPosition, state.setValue(ArcBlock.LIT, active), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag out, HolderLookup.Provider registries) {
        super.saveAdditional(out, registries);
        battery().save(out, "energy");
        out.putInt("progress", progress);
        out.putString("infuse_type", infusion.id);
        out.putInt("infuse_amount", infuseAmount);
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        battery = new BarelyCoreBattery(Rules.machineBuffer(tier("capacity")), INPUT_RATE, 0, this::setChanged);
        battery.load(input, "energy");
        progress = input.getInt("progress");
        infusion = Infusion.byId(input.getString("infuse_type"));
        infuseAmount = input.getInt("infuse_amount");
        if (infusion == Infusion.NONE || infuseAmount <= 0) {
            infusion = Infusion.NONE;
            infuseAmount = 0;
        }
    }
}
