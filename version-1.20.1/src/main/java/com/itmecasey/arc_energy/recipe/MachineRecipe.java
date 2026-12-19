package com.itmecasey.arc_energy.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.itmecasey.arc_energy.ModContent;
import java.util.ArrayList;
import java.util.List;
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

/** A pulverizing (one input) or refining (two inputs, either order) recipe. */
public class MachineRecipe implements Recipe<MachineInput> {
    private final ResourceLocation id;
    private final boolean refining;
    private final List<Ingredient> ingredients;
    private final ItemStack result;
    private final int energy;
    private final int time;

    MachineRecipe(ResourceLocation id, boolean refining, List<Ingredient> ingredients, ItemStack result, int energy, int time) {
        this.id = id;
        this.refining = refining;
        this.ingredients = ingredients;
        this.result = result;
        this.energy = energy;
        this.time = time;
    }

    public static RecipeSerializer<MachineRecipe> serializer(boolean refining) {
        return new RecipeSerializer<>() {
            @Override
            public MachineRecipe fromJson(ResourceLocation id, JsonObject json) {
                JsonArray arr = GsonHelper.getAsJsonArray(json, "ingredients");
                List<Ingredient> list = new ArrayList<>();
                for (JsonElement el : arr) {
                    list.add(Ingredient.fromJson(el));
                }
                ItemStack out = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
                int energy = GsonHelper.getAsInt(json, "energy");
                int time = GsonHelper.getAsInt(json, "time");
                return new MachineRecipe(id, refining, list, out, energy, time);
            }

            @Override
            public MachineRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
                int n = buf.readVarInt();
                List<Ingredient> list = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    list.add(Ingredient.fromNetwork(buf));
                }
                ItemStack out = buf.readItem();
                int energy = buf.readVarInt();
                int time = buf.readVarInt();
                return new MachineRecipe(id, refining, list, out, energy, time);
            }

            @Override
            public void toNetwork(FriendlyByteBuf buf, MachineRecipe recipe) {
                buf.writeVarInt(recipe.ingredients.size());
                for (Ingredient ing : recipe.ingredients) {
                    ing.toNetwork(buf);
                }
                buf.writeItem(recipe.result);
                buf.writeVarInt(recipe.energy);
                buf.writeVarInt(recipe.time);
            }
        };
    }

    public List<Ingredient> ingredients() {
        return ingredients;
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
    public ItemStack assemble(MachineInput input, RegistryAccess registries) {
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
        return refining ? ModContent.REFINING_SERIALIZER : ModContent.PULVERIZING_SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return refining ? ModContent.REFINING : ModContent.PULVERIZING;
    }
}
