package com.itmecasey.arc_energy.recipe;

import com.google.gson.JsonObject;
import com.itmecasey.arc_energy.Infusion;
import com.itmecasey.arc_energy.ModContent;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/** An Arc Infuser recipe: blends a base item with an amount of an internal {@link Infusion} buffer. */
public class InfusingRecipe implements Recipe<InfusingInput> {
    private final ResourceLocation id;
    private final Ingredient base;
    private final String infuse;
    private final int amount;
    private final ItemStack result;
    private final int energy;
    private final int time;

    public InfusingRecipe(ResourceLocation id, Ingredient base, String infuse, int amount, ItemStack result, int energy, int time) {
        this.id = id;
        this.base = base;
        this.infuse = infuse;
        this.amount = amount;
        this.result = result;
        this.energy = energy;
        this.time = time;
    }

    public static RecipeSerializer<InfusingRecipe> serializer() {
        return new RecipeSerializer<>() {
            @Override
            public InfusingRecipe fromJson(ResourceLocation id, JsonObject json) {
                Ingredient base = Ingredient.fromJson(json.get("base"));
                String infuse = GsonHelper.getAsString(json, "infuse");
                int amount = GsonHelper.getAsInt(json, "amount");
                ItemStack out = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
                int energy = GsonHelper.getAsInt(json, "energy");
                int time = GsonHelper.getAsInt(json, "time");
                return new InfusingRecipe(id, base, infuse, amount, out, energy, time);
            }

            @Override
            public InfusingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
                Ingredient base = Ingredient.fromNetwork(buf);
                String infuse = buf.readUtf();
                int amount = buf.readVarInt();
                ItemStack out = buf.readItem();
                int energy = buf.readVarInt();
                int time = buf.readVarInt();
                return new InfusingRecipe(id, base, infuse, amount, out, energy, time);
            }

            @Override
            public void toNetwork(FriendlyByteBuf buf, InfusingRecipe recipe) {
                recipe.base.toNetwork(buf);
                buf.writeUtf(recipe.infuse);
                buf.writeVarInt(recipe.amount);
                buf.writeItem(recipe.result);
                buf.writeVarInt(recipe.energy);
                buf.writeVarInt(recipe.time);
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
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public boolean matches(InfusingInput input, Level level) {
        return input.infusion() != Infusion.NONE
                && input.infusion().id.equals(infuse)
                && input.amount() >= amount
                && base.test(input.base());
    }

    @Override
    public ItemStack assemble(InfusingInput input, RegistryAccess registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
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
    public RecipeSerializer<?> getSerializer() {
        return ModContent.INFUSING_SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return ModContent.INFUSING;
    }
}
