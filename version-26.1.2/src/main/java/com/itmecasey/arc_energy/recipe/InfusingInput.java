package com.itmecasey.arc_energy.recipe;

import com.itmecasey.arc_energy.Infusion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** Base item + live internal infusion buffer state fed into an Arc Infuser recipe check. */
public record InfusingInput(ItemStack base, Infusion infusion, int amount) implements RecipeInput {
    @Override
    public ItemStack getItem(int index) {
        return base;
    }

    @Override
    public int size() {
        return 1;
    }
}
