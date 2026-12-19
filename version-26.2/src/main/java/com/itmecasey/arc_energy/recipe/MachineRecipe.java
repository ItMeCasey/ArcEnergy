package com.itmecasey.arc_energy.recipe;

import com.itmecasey.arc_energy.ModContent;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** A pulverizing (one input) or refining (two inputs, either order) recipe. */
public class MachineRecipe implements Recipe<MachineInput> {
    private final boolean refining;
    private final Recipe.CommonInfo commonInfo;
    private final List<Ingredient> ingredients;
    private final ItemStackTemplate result;
    private final int energy;
    private final int time;

    MachineRecipe(boolean refining, Recipe.CommonInfo commonInfo, List<Ingredient> ingredients, ItemStackTemplate result, int energy, int time) {
        this.refining = refining;
        this.commonInfo = commonInfo;
        this.ingredients = ingredients;
        this.result = result;
        this.energy = energy;
        this.time = time;
    }

    public static RecipeSerializer<MachineRecipe> serializer(boolean refining) {
        int inputs = refining ? 2 : 1;
        MapCodec<MachineRecipe> codec = RecordCodecBuilder.mapCodec(i -> i.group(
                        Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
                        Ingredient.CODEC.listOf(inputs, inputs).fieldOf("ingredients").forGetter(MachineRecipe::ingredients),
                        ItemStackTemplate.CODEC.fieldOf("result").forGetter(MachineRecipe::result),
                        ExtraCodecs.POSITIVE_INT.fieldOf("energy").forGetter(MachineRecipe::energy),
                        ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(MachineRecipe::time))
                .apply(i, (info, in, out, fe, t) -> new MachineRecipe(refining, info, in, out, fe, t)));
        StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> stream = StreamCodec.composite(
                Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list(2)), MachineRecipe::ingredients,
                ItemStackTemplate.STREAM_CODEC, MachineRecipe::result,
                ByteBufCodecs.VAR_INT, MachineRecipe::energy,
                ByteBufCodecs.VAR_INT, MachineRecipe::time,
                (info, in, out, fe, t) -> new MachineRecipe(refining, info, in, out, fe, t));
        return new RecipeSerializer<>(codec, stream);
    }

    public List<Ingredient> ingredients() {
        return ingredients;
    }

    public ItemStackTemplate result() {
        return result;
    }

    public int energy() {
        return energy;
    }

    public int time() {
        return time;
    }

    @Override
    public boolean matches(MachineInput input, Level level) {
        if (input.size() != ingredients.size()) {
            return false;
        }
        if (input.size() == 1) {
            return ingredients.get(0).test(input.getItem(0));
        }
        ItemStack a = input.getItem(0);
        ItemStack b = input.getItem(1);
        return ingredients.get(0).test(a) && ingredients.get(1).test(b) || ingredients.get(0).test(b) && ingredients.get(1).test(a);
    }

    @Override
    public ItemStack assemble(MachineInput input) {
        return result.create();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return commonInfo.showNotification();
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public RecipeSerializer<MachineRecipe> getSerializer() {
        return refining ? ModContent.REFINING_SERIALIZER : ModContent.PULVERIZING_SERIALIZER;
    }

    @Override
    public RecipeType<MachineRecipe> getType() {
        return refining ? ModContent.REFINING : ModContent.PULVERIZING;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }
}
