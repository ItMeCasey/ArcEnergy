package com.itmecasey.arc_energy.multiblock;

import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BusBlockEntity extends BlockEntity {
    private boolean output = true;
    private int ioRate = Rules.BUS_IO;
    private BarelyCoreBattery battery = make();

    public BusBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.busType(), pos, state);
    }

    private BarelyCoreBattery make() {
        return new BarelyCoreBattery(Math.max(Rules.BUS_BUFFER, ioRate * 2), output ? 0 : ioRate, output ? ioRate : 0, this::setChanged);
    }

    public int ioRate() {
        return ioRate;
    }

    public void setIoRate(int rate) {
        if (rate <= 0 || rate == ioRate) {
            return;
        }
        int kept = battery.amount();
        ioRate = rate;
        battery = make();
        battery.set(Math.min(kept, battery.capacity()));
        setChanged();
    }

    public BarelyCoreBattery battery() {
        return battery;
    }

    public boolean output() {
        return output;
    }

    public void setOutput(boolean value) {
        if (value == output) {
            return;
        }
        int kept = battery.amount();
        output = value;
        battery = make();
        battery.set(kept);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag out, HolderLookup.Provider registries) {
        super.saveAdditional(out, registries);
        out.putBoolean("output", output);
        battery.save(out, "energy");
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        output = !input.contains("output") || input.getBoolean("output");
        battery = make();
        battery.load(input, "energy");
    }
}
