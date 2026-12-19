package com.itmecasey.arc_energy.machine;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.ModInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Which plain slot takes what, and which are outputs. */
public final class MachineSlots {
    private MachineSlots() {
    }

    public static boolean isOutput(Kind kind, int slot) {
        return switch (kind) {
            case PULVERIZER -> slot == 1;
            case REFINER, INFUSER -> slot == 2;
            case REACTOR -> slot == 3;
            default -> false;
        };
    }

    public static Infusion infusionOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return Infusion.NONE;
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return ModInfo.ID.equals(key.getNamespace()) ? Infusion.byItemId(key.getPath()) : Infusion.NONE;
    }

    public static boolean accepts(Kind kind, int slot, ItemStack stack) {
        if (isOutput(kind, slot)) {
            return false;
        }
        if (kind == Kind.INFUSER) {
            boolean isInfuse = infusionOf(stack) != Infusion.NONE;
            return slot == 0 ? isInfuse : !isInfuse;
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
