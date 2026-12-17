package com.itmecasey.arc_energy.multiblock;

import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.Rules;
import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class BusBlockEntity extends BlockEntity {
    private boolean output = true;
    private BarelyCoreBattery battery = make();

    public BusBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.busType(), pos, state);
    }

    private BarelyCoreBattery make() {
        return new BarelyCoreBattery(Rules.BUS_BUFFER, output ? 0 : Rules.BUS_IO, output ? Rules.BUS_IO : 0, this::setChanged);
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
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("output", output);
        battery.save(out, "energy");
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        output = input.getBooleanOr("output", true);
        battery = make();
        battery.load(input, "energy");
    }
}
