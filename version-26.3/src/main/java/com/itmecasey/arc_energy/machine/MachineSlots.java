package com.itmecasey.arc_energy.machine;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import net.minecraft.world.item.ItemStack;

/** Which plain slot takes what, and which are outputs. */
public final class MachineSlots {
    private MachineSlots() {
    }

    public static boolean isOutput(Kind kind, int slot) {
        return switch (kind) {
            case PULVERIZER -> slot == 1;
            case REFINER -> slot == 2;
            case REACTOR -> slot == 3;
            default -> false;
        };
    }

    public static boolean accepts(Kind kind, int slot, ItemStack stack) {
        if (isOutput(kind, slot)) {
            return false;
        }
        if (kind != Kind.REACTOR) {
            return true;
        }
        String item = switch (slot) {
            case 0 -> "charged_arc_fuel_rod";
            case 1 -> "voltite_crystal";
            default -> "heliox_prism";
        };
        return stack.is(ModContent.items().get(item));
    }
}
