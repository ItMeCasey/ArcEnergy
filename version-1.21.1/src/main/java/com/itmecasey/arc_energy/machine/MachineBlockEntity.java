package com.itmecasey.arc_energy.machine;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.arc_energy.recipe.MachineInput;
import com.itmecasey.arc_energy.recipe.MachineRecipe;
import com.itmecasey.arc_energy.script.ScriptEvents;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The Arc Pulverizer and the Resonance Refiner. */
public class MachineBlockEntity extends ArcBlockEntity {
    private static final int INPUT_RATE = 100_000;

    private BarelyCoreBattery battery;
    private int progress;
    private int needed;
    private int using;

    public MachineBlockEntity(Kind kind, BlockPos pos, BlockState state) {
        super(kind == Kind.REFINER ? ModContent.refinerType() : ModContent.pulverizerType(), kind, pos, state);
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
        return index == 1 && needed > 0 ? progress * 1000 / needed : 0;
    }

    @Override
    public void serverTick() {
        using = 0;
        ServerLevel server = (ServerLevel) level;
        int output = kind.plain - 1;
        List<ItemStack> inputs = items.subList(0, output);
        if (inputs.stream().anyMatch(ItemStack::isEmpty)) {
            progress = 0;
            syncLit(false);
            return;
        }
        MachineInput input = new MachineInput(List.copyOf(inputs));
        MachineRecipe recipe = server.getRecipeManager()
                .getRecipeFor(kind == Kind.REFINER ? ModContent.REFINING : ModContent.PULVERIZING, input, server)
                .map(RecipeHolder::value).orElse(null);
        if (recipe == null) {
            progress = 0;
            syncLit(false);
            return;
        }
        ItemStack result = recipe.assemble(input, server.registryAccess());
        ItemStack there = items.get(output);
        if (!there.isEmpty() && (!ItemStack.isSameItemSameComponents(there, result) || there.getCount() + result.getCount() > there.getMaxStackSize())) {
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
        inputs.forEach(stack -> stack.shrink(1));
        if (there.isEmpty()) {
            items.set(output, result);
        } else {
            there.grow(result.getCount());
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
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        battery = new BarelyCoreBattery(Rules.machineBuffer(tier("capacity")), INPUT_RATE, 0, this::setChanged);
        battery.load(input, "energy");
        progress = input.getInt("progress");
    }
}
