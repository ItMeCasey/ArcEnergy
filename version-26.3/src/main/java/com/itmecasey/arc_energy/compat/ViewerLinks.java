package com.itmecasey.arc_energy.compat;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import net.minecraft.world.item.ItemStack;

/** Opens an item's recipes or uses in whichever recipe viewer is installed. Each viewer's classes are only touched when it is loaded. */
public final class ViewerLinks {
    private ViewerLinks() {
    }

    public static void show(ItemStack stack, boolean uses) {
        if (BarelyCoreMods.isLoaded("bei")) {
            try {
                Class.forName("com.itmecasey.bei.client.ViewerFacade").getMethod("showRecipes", ItemStack.class, boolean.class).invoke(null, stack, uses);
            } catch (ReflectiveOperationException e) {
                System.err.println("Arc Energy could not open BEI: " + e);
            }
        } else if (BarelyCoreMods.isLoaded("jei")) {
            com.itmecasey.arc_energy.compat.jei.ArcJeiPlugin.show(stack, uses);
        } else if (BarelyCoreMods.isLoaded("roughlyenoughitems")) {
            com.itmecasey.arc_energy.compat.rei.ReiViewer.show(stack, uses);
        }
    }
}
