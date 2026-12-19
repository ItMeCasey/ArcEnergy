package com.itmecasey.arc_energy.recipe;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.ModContent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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

/** An Arc Infuser recipe: blends a base item with an amount of an internal {@link Infusion} buffer. */
public class InfusingRecipe implements Recipe<InfusingInput> {
    private final Recipe.CommonInfo commonInfo;
    private final Ingredient base;
    private final String infuse;
    private final int amount;
    private final ItemStackTemplate result;
    private final int energy;
    private final int time;

    public InfusingRecipe(Recipe.CommonInfo commonInfo, Ingredient base, String infuse, int amount,
                          ItemStackTemplate result, int energy, int time) {
        this.commonInfo = commonInfo;
        this.base = base;
        this.infuse = infuse;
        this.amount = amount;
        this.result = result;
        this.energy = energy;
        this.time = time;
    }

    public static RecipeSerializer<InfusingRecipe> serializer() {
        MapCodec<InfusingRecipe> codec = RecordCodecBuilder.mapCodec(i -> i.group(
                        Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
                        Ingredient.CODEC.fieldOf("base").forGetter(InfusingRecipe::base),
                        Codec.STRING.fieldOf("infuse").forGetter(InfusingRecipe::infuse),
                        ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(InfusingRecipe::amount),
                        ItemStackTemplate.CODEC.fieldOf("result").forGetter(InfusingRecipe::result),
                        ExtraCodecs.POSITIVE_INT.fieldOf("energy").forGetter(InfusingRecipe::energy),
                        ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(InfusingRecipe::time))
                .apply(i, InfusingRecipe::new));
        StreamCodec<RegistryFriendlyByteBuf, InfusingRecipe> stream = StreamCodec.composite(
                Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
                Ingredient.CONTENTS_STREAM_CODEC, InfusingRecipe::base,
                ByteBufCodecs.STRING_UTF8, InfusingRecipe::infuse,
                ByteBufCodecs.VAR_INT, InfusingRecipe::amount,
                ItemStackTemplate.STREAM_CODEC, InfusingRecipe::result,
                ByteBufCodecs.VAR_INT, InfusingRecipe::energy,
                ByteBufCodecs.VAR_INT, InfusingRecipe::time,
                InfusingRecipe::new);
        return new RecipeSerializer<>(codec, stream);
    }

    public Ingredient base() {
        return base;
    }

    public String infuse() {
        return infuse;
    }

    public Infusion infusionType() {
        return Infusion.byId(infuse);
    }

    public int amount() {
        return amount;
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
    public boolean matches(InfusingInput input, Level level) {
        return input.infusion() != Infusion.NONE
                && input.infusion().id.equals(infuse)
                && input.amount() >= amount
                && base.test(input.base());
    }

    @Override
    public ItemStack assemble(InfusingInput input) {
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
    public RecipeSerializer<InfusingRecipe> getSerializer() {
        return ModContent.INFUSING_SERIALIZER;
    }

    @Override
    public RecipeType<InfusingRecipe> getType() {
        return ModContent.INFUSING;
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
