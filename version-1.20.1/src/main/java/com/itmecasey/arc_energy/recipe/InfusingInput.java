package com.itmecasey.arc_energy.recipe;

import com.itmecasey.arc_energy.Infusion;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Base item + live internal infusion buffer state fed into an Arc Infuser recipe check. */
public record InfusingInput(ItemStack base, Infusion infusion, int amount) implements Container {
    public int size() {
        return 1;
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return base.isEmpty();
    }

    @Override
    public ItemStack getItem(int index) {
        return base;
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItem(int index, ItemStack stack) {
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
    }
}
