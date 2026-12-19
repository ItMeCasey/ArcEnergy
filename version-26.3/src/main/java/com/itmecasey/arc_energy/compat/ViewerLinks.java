package com.itmecasey.arc_energy.compat;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import net.minecraft.world.item.ItemStack;

/** Opens an item's recipes or uses in whichever recipe viewer is installed. Uses reflection so no viewer package is referenced from main. */
public final class ViewerLinks {
    private ViewerLinks() {
    }

    public static void show(ItemStack stack, boolean uses) {
        if (BarelyCoreMods.isLoaded("bei")) {
            invoke("com.itmecasey.bei.client.ViewerFacade", "showRecipes", stack, uses, "BEI");
        } else if (BarelyCoreMods.isLoaded("jei")) {
            invoke("com.itmecasey.arc_energy.compat.jei.ArcJeiPlugin", "show", stack, uses, "JEI");
        } else if (BarelyCoreMods.isLoaded("roughlyenoughitems")) {
            invoke("com.itmecasey.arc_energy.compat.rei.ReiViewer", "show", stack, uses, "REI");
        }
    }

    private static void invoke(String className, String methodName, ItemStack stack, boolean uses, String label) {
        try {
            Class.forName(className).getMethod(methodName, ItemStack.class, boolean.class).invoke(null, stack, uses);
        } catch (ReflectiveOperationException | LinkageError e) {
            System.err.println("Arc Energy could not open " + label + ": " + e);
        }
    }
}
