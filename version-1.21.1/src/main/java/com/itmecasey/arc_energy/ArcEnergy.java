package com.itmecasey.arc_energy;

import com.itmecasey.arc_energy.script.ArcEnergyApi;
import com.itmecasey.arc_energy.script.KubeJsBridge;
import com.itmecasey.arc_energy.script.ModJsBridge;
import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.flora.BarelyCoreFlora;
import com.itmecasey.barelycore.api.flora.BiomeSpawn;
import com.itmecasey.barelycore.api.material.OreWorldgen;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations.Entry;
import com.itmecasey.barelycore.api.registration.BarelyCoreTabs;
import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Everything the mod registers and wires up, through Barely Core. */
public final class ArcEnergy {
    private static final String BOOK_GIVEN = "arc_energy_guide_book";

    private ArcEnergy() {
    }

    public static void init(java.nio.file.Path gameDir) {
        Config.register();

        List<Entry<Block>> blocks = new ArrayList<>();
        for (String name : Names.BLOCKS) {
            blocks.add(new Entry<>(ModInfo.ID, name, id -> ModContent.blocks().get(name)));
        }
        BarelyCoreRegistrations.registerAll(Registries.BLOCK, blocks);

        List<Entry<Item>> items = new ArrayList<>();
        for (String name : Names.ITEMS) {
            items.add(new Entry<>(ModInfo.ID, name, id -> ModContent.items().get(name)));
        }
        BarelyCoreRegistrations.registerAll(Registries.ITEM, items);

        List<Entry<BlockEntityType<?>>> types = new ArrayList<>();
        for (String name : Names.ENTITIES) {
            types.add(new Entry<>(ModInfo.ID, name, id -> ModContent.entityType(name)));
        }
        BarelyCoreRegistrations.registerAll(Registries.BLOCK_ENTITY_TYPE, types);

        List<Entry<DataComponentType<?>>> components = List.of(new Entry<>(ModInfo.ID, "from", id -> ModContent.FROM));
        BarelyCoreRegistrations.registerAll(Registries.DATA_COMPONENT_TYPE, components);

        List<Entry<RecipeType<?>>> recipeTypes = List.of(
                new Entry<>(ModInfo.ID, "pulverizing", id -> ModContent.PULVERIZING),
                new Entry<>(ModInfo.ID, "refining", id -> ModContent.REFINING),
                new Entry<>(ModInfo.ID, "infusing", id -> ModContent.INFUSING));
        BarelyCoreRegistrations.registerAll(Registries.RECIPE_TYPE, recipeTypes);

        List<Entry<RecipeSerializer<?>>> serializers = List.of(
                new Entry<>(ModInfo.ID, "pulverizing", id -> ModContent.PULVERIZING_SERIALIZER),
                new Entry<>(ModInfo.ID, "refining", id -> ModContent.REFINING_SERIALIZER),
                new Entry<>(ModInfo.ID, "infusing", id -> ModContent.INFUSING_SERIALIZER));
        BarelyCoreRegistrations.registerAll(Registries.RECIPE_SERIALIZER, serializers);

        BarelyCoreStorages.exposeEnergy(ModContent::pulverizerType, (entity, side) -> entity.battery());
        BarelyCoreStorages.exposeEnergy(ModContent::refinerType, (entity, side) -> entity.battery());
        BarelyCoreStorages.exposeEnergy(ModContent::infuserType, (entity, side) -> entity.battery());
        BarelyCoreStorages.exposeEnergy(ModContent::busType, (entity, side) -> entity.battery());
        BarelyCoreStorages.exposeEnergy(ModContent::pylonType, (entity, side) -> entity.battery());
        BarelyCoreStorages.exposeEnergy(ModContent::substationType, (entity, side) -> entity.substationBuffer());
        BarelyCoreStorages.exposeItems(ModContent::pulverizerType, (entity, side) -> entity);
        BarelyCoreStorages.exposeItems(ModContent::refinerType, (entity, side) -> entity);
        BarelyCoreStorages.exposeItems(ModContent::infuserType, (entity, side) -> entity);
        BarelyCoreStorages.exposeItems(ModContent::reactorType, (entity, side) -> entity);

        Menus.register();
        com.itmecasey.arc_energy.multiblock.BlueprintPacket.register();
        com.itmecasey.arc_energy.compat.RecipeSyncPacket.register();

        BarelyCoreTabs.register(ModInfo.ID, "main", Component.translatable("itemGroup.arc_energy"),
                () -> ModContent.items().get("reactor_controller"), output -> ModContent.items().values().forEach(output::accept));

        for (OreWorldgen.OreSpec spec : ArcMaterials.WORLDGEN) {
            BarelyCoreFlora.registerOreSpawn(
                    ResourceLocation.fromNamespaceAndPath(spec.namespace(), spec.featureId()),
                    BiomeSpawn.inBiomes(spec.biomes().toArray(String[]::new)));
        }

        BarelyCoreEvents.playerJoin(player -> {
            ArcEnergy.giveBook(player);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.itmecasey.arc_energy.compat.RecipeSyncPacket.sendTo(sp);
            }
        });
        BarelyCoreEvents.chunkLoaded((level, chunk) -> com.itmecasey.arc_energy.pylon.PylonBlock.showOrphans(chunk));
        BarelyCoreEvents.serverStarted(ArcEnergyApi::attach);
        BarelyCoreEvents.serverStopping(server -> ArcEnergyApi.attach(null));
        if (BarelyCoreMods.isLoaded("modjs")) {
            ModJsBridge.install();
        }
        if (BarelyCoreMods.isLoaded("kubejs")) {
            KubeJsBridge.install(gameDir);
        }
    }

    public static void giveBook(Player player) {
        if (player.getTags().contains(BOOK_GIVEN)) {
            return;
        }
        player.addTag(BOOK_GIVEN);
        ItemStack book = new ItemStack(ModContent.items().get("guide_book"));
        if (!player.getInventory().add(book)) {
            Block.popResource(player.level(), player.blockPosition(), book);
        }
    }
}
