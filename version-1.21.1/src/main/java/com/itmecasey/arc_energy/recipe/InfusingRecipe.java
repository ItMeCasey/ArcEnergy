package com.itmecasey.arc_energy.recipe;

import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.ModContent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** An Arc Infuser recipe: blends a base item with an amount of an internal {@link Infusion} buffer. */
public class InfusingRecipe implements Recipe<InfusingInput> {
    private final Ingredient base;
    private final String infuse;
    private final int amount;
    private final ItemStack result;
    private final int energy;
    private final int time;

    public InfusingRecipe(Ingredient base, String infuse, int amount, ItemStack result, int energy, int time) {
        this.base = base;
        this.infuse = infuse;
        this.amount = amount;
        this.result = result;
        this.energy = energy;
        this.time = time;
    }

    public static RecipeSerializer<InfusingRecipe> serializer() {
        MapCodec<InfusingRecipe> codec = RecordCodecBuilder.mapCodec(i -> i.group(
                        Ingredient.CODEC_NONEMPTY.fieldOf("base").forGetter(InfusingRecipe::base),
                        Codec.STRING.fieldOf("infuse").forGetter(InfusingRecipe::infuse),
                        ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(InfusingRecipe::amount),
                        ItemStack.STRICT_CODEC.fieldOf("result").forGetter(InfusingRecipe::result),
                        ExtraCodecs.POSITIVE_INT.fieldOf("energy").forGetter(InfusingRecipe::energy),
                        ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(InfusingRecipe::time))
                .apply(i, InfusingRecipe::new));
        StreamCodec<RegistryFriendlyByteBuf, InfusingRecipe> stream = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, InfusingRecipe::base,
                ByteBufCodecs.STRING_UTF8, InfusingRecipe::infuse,
                ByteBufCodecs.VAR_INT, InfusingRecipe::amount,
                ItemStack.STREAM_CODEC, InfusingRecipe::result,
                ByteBufCodecs.VAR_INT, InfusingRecipe::energy,
                ByteBufCodecs.VAR_INT, InfusingRecipe::time,
                InfusingRecipe::new);
        return new RecipeSerializer<>() {
            @Override
            public MapCodec<InfusingRecipe> codec() {
                return codec;
            }

            @Override
            public StreamCodec<RegistryFriendlyByteBuf, InfusingRecipe> streamCodec() {
                return stream;
            }
        };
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

    public ItemStack result() {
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
    public ItemStack assemble(InfusingInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public String getGroup() {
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
}
